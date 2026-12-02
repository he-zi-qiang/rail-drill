package com.zwzl.qgen.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zwzl.ai.AiGateway;
import com.zwzl.ai.AiScene;
import com.zwzl.ai.AiUnavailableException;
import com.zwzl.common.BizException;
import com.zwzl.common.DetailedBizException;
import com.zwzl.common.ErrorCode;
import com.zwzl.kb.entity.KbChunk;
import com.zwzl.kb.mapper.KpChunkMapper;
import com.zwzl.kb.service.KbService;
import com.zwzl.qgen.entity.AiQuestionTask;
import com.zwzl.qgen.mapper.AiQuestionTaskMapper;
import com.zwzl.question.entity.Question;
import com.zwzl.question.mapper.KnowledgePointMapper;
import com.zwzl.question.mapper.QuestionMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * AI 智能出题（M5）：检索知识点关联的条款 → 每 5 题一批调用 QGEN（JSON）→ 程序校验 → 写入“待审核”。
 * 校验规则：单选恰 1 个答案、多选至少 2 个、答案在选项中、判断为 T/F；sourceQuote 归一化后须出自来源条款；
 * 与已有题干的二元组相似度 ≥ 0.92 视为重复。不合格的整批带错误信息重试 1 次，仍不合格的题丢弃。
 */
@Service
public class QgenService {
    private static final Logger log = LoggerFactory.getLogger(QgenService.class);
    private final AiQuestionTaskMapper taskMapper;
    private final QuestionMapper qMapper;
    private final KpChunkMapper kpChunkMapper;
    private final KbService kb;
    private final AiGateway ai;
    private final ObjectMapper om;
    private final JdbcTemplate jdbc;
    private final KnowledgePointMapper kpMapper;
    private final ExecutorService pool = Executors.newFixedThreadPool(2);   // 出题全局并发 2

    public QgenService(AiQuestionTaskMapper taskMapper, QuestionMapper qMapper, KpChunkMapper kpChunkMapper, KbService kb, AiGateway ai, ObjectMapper om,
                       JdbcTemplate jdbc, KnowledgePointMapper kpMapper) {
        this.taskMapper = taskMapper; this.qMapper = qMapper; this.kpChunkMapper = kpChunkMapper; this.kb = kb; this.ai = ai; this.om = om;
        this.jdbc = jdbc; this.kpMapper = kpMapper;
    }

    public AiQuestionTask create(long userId, long kpId, String qType, int count, int difficulty) {
        if (count < 1 || count > 10 || difficulty < 1 || difficulty > 3 || !List.of("SINGLE", "MULTI", "JUDGE").contains(qType))
            throw new BizException(ErrorCode.PARAM_INVALID);
        if (kpChunkMapper.chunks(kpId).isEmpty()) throw new BizException(ErrorCode.QGEN_NO_SOURCE);
        AiQuestionTask t = new AiQuestionTask();
        t.setKpId(kpId); t.setQType(qType); t.setCount(count); t.setDifficulty(difficulty); t.setStatus("PENDING");
        t.setProgress(0); t.setGeneratedCount(0); t.setPassedCount(0); t.setCreatedBy(userId); t.setCreateTime(LocalDateTime.now());
        taskMapper.insert(t);
        pool.submit(() -> run(t.getId(), userId));
        return t;
    }

    void run(long taskId, long userId) {
        AiQuestionTask t = taskMapper.selectById(taskId);
        t.setStatus("RUNNING"); taskMapper.updateById(t);
        List<KbChunk> src = kb.byIds(kpChunkMapper.chunks(t.getKpId()));
        StringBuilder ctx = new StringBuilder();
        src.forEach(c -> ctx.append("[").append(c.getId()).append("] ").append(c.getContent()).append("\n"));
        int remaining = t.getCount(), generated = 0, passed = 0;
        try {
            while (remaining > 0) {
                int n = Math.min(5, remaining);
                String err = null;
                List<Map<String, Object>> ok = new ArrayList<>();
                for (int attempt = 0; attempt < 2 && ok.size() < n; attempt++) {
                    List<Map<String, Object>> batch = generate(ctx.toString(), t, n - ok.size(), err, userId);
                    generated += batch.size();
                    List<String> errors = new ArrayList<>();
                    for (Map<String, Object> q : batch) {
                        if (ok.size() >= n) break;
                        String e = validate(q, src, t.getQType());
                        if (e == null && ok.stream().anyMatch(o -> similar(String.valueOf(o.get("stem")), String.valueOf(q.get("stem"))))) e = "与本批其他题目重复";
                        if (e == null) ok.add(q); else errors.add(e);
                    }
                    err = errors.isEmpty() ? null : String.join("；", errors);
                }
                for (Map<String, Object> q : ok) { save(q, t); passed++; }
                remaining -= n;
                t.setProgress((int) ((t.getCount() - remaining) * 100.0 / t.getCount())); t.setGeneratedCount(generated); t.setPassedCount(passed);
                taskMapper.updateById(t);
            }
            t.setStatus("DONE");
        } catch (AiUnavailableException e) {
            t.setStatus("FAILED"); t.setErrorMsg("AI 服务不可用，可稍后重试，或在题库中手工录题");
        }
        t.setGeneratedCount(generated); t.setPassedCount(passed); t.setProgress(100);
        taskMapper.updateById(t);
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> generate(String ctx, AiQuestionTask t, int n, String lastError, long userId) {
        String typeDesc = Map.of("SINGLE", "单选题（4 个选项，恰 1 个正确）", "MULTI", "多选题（4 个选项，至少 2 个正确，答案用英文逗号分隔）", "JUDGE", "判断题（答案为 T 或 F，无选项）").get(t.getQType());
        String user = "依据以下条款出 " + n + " 道" + typeDesc + "，难度 " + t.getDifficulty() + "（1 识记、2 理解、3 应用）。干扰项来自同一条款的相近概念，不要出现“以上都对”。\n"
                + "输出 JSON：{\"questions\":[{\"stem\":\"\",\"options\":[{\"key\":\"A\",\"text\":\"\"}],\"answer\":\"A\",\"analysis\":\"\",\"sourceChunkId\":条款编号数字,\"sourceQuote\":\"条款原文片段\"}]}\n"
                + (lastError == null ? "" : "上一批存在问题：" + lastError + "，请修正。\n") + "条款：\n" + ctx;
        Map<String, Object> r = ai.structured(AiScene.QGEN, "你是城轨站务培训的出题助手，只依据给定条款出题，输出 JSON。", user, userId);
        return (List<Map<String, Object>>) r.getOrDefault("questions", List.of());
    }

    @SuppressWarnings("unchecked")
    String validate(Map<String, Object> q, List<KbChunk> src, String type) {
        String stem = String.valueOf(q.getOrDefault("stem", ""));
        String answer = String.valueOf(q.getOrDefault("answer", "")).replace(" ", "");
        if (stem.isBlank()) return "题干为空";
        if ("JUDGE".equals(type)) { if (!answer.equals("T") && !answer.equals("F")) return "判断题答案须为 T 或 F"; }
        else {
            List<Map<String, Object>> opts = (List<Map<String, Object>>) q.getOrDefault("options", List.of());
            Set<String> keys = new HashSet<>(); opts.forEach(o -> keys.add(String.valueOf(o.get("key"))));
            List<String> ans = List.of(answer.split(","));
            if (opts.size() < 3 || !keys.containsAll(ans)) return "答案不在选项中";
            if ("SINGLE".equals(type) && ans.size() != 1) return "单选题只能有一个答案";
            if ("MULTI".equals(type) && ans.size() < 2) return "多选题至少两个答案";
        }
        String quote = norm(String.valueOf(q.getOrDefault("sourceQuote", "")));
        if (quote.length() < 4 || src.stream().noneMatch(c -> norm(c.getContent()).contains(quote))) return "出处原文不在来源条款中";
        for (Question e : qMapper.selectList(Wrappers.<Question>lambdaQuery().eq(Question::getDeleted, 0))) {
            if (similar(stem, e.getStem())) return "与已有题目重复";
        }
        q.put("_sourceChunkId", src.stream().filter(c -> norm(c.getContent()).contains(quote)).findFirst().get().getId());
        return null;
    }

    private void save(Map<String, Object> q, AiQuestionTask t) throws RuntimeException {
        Question x = new Question();
        x.setQType(t.getQType()); x.setStem(String.valueOf(q.get("stem")));
        try { x.setOptions("JUDGE".equals(t.getQType()) ? null : om.writeValueAsString(q.get("options"))); } catch (Exception e) { throw new IllegalStateException(e); }
        x.setAnswer(String.valueOf(q.get("answer")).replace(" ", "")); x.setAnalysis(String.valueOf(q.getOrDefault("analysis", "")));
        x.setDifficulty(t.getDifficulty()); x.setKpId(t.getKpId()); x.setSource("AI"); x.setReviewStatus("PENDING");
        x.setSourceChunkId(((Number) q.get("_sourceChunkId")).longValue()); x.setSourceQuote(String.valueOf(q.get("sourceQuote")));
        x.setTaskId(t.getId()); x.setCreatedBy(t.getCreatedBy()); x.setCreateTime(LocalDateTime.now()); x.setDeleted(0);
        qMapper.insert(x);
    }

    public AiQuestionTask get(long id) { AiQuestionTask t = taskMapper.selectById(id); if (t == null) throw new BizException(ErrorCode.NOT_FOUND); return t; }
    public List<AiQuestionTask> list() { return taskMapper.selectList(Wrappers.<AiQuestionTask>lambdaQuery().orderByDesc(AiQuestionTask::getId)); }

    /** 审核时修改的字段（null 表示不改） */
    public record EditFields(String stem, String options, String answer, String analysis, Integer difficulty, Long kpId) {}

    /**
     * 修改后通过：教员在审核页修改 AI 题的题干、选项、答案、解析、难度、知识点后入库。
     * 修改后按人工录题相同的规则重新校验（与 QuestionController.validate 一致），并检查与已有题干是否重复；
     * 实际有字段变化时在 question.review_edited 记 1，用于区分“直接通过 / 修改后通过”。
     */
    @Transactional
    public Map<String, Object> approveWithEdit(long questionId, EditFields f) {
        Question q = qMapper.selectById(questionId);
        if (q == null || Integer.valueOf(1).equals(q.getDeleted())) throw new BizException(ErrorCode.NOT_FOUND);
        if (!"AI".equals(q.getSource())) throw new BizException(ErrorCode.QGEN_NOT_AI_QUESTION);
        if (!"PENDING".equals(q.getReviewStatus())) throw new BizException(ErrorCode.QGEN_ALREADY_REVIEWED);

        List<String> changed = new ArrayList<>();
        String type = q.getQType();
        if (f.stem() != null && !f.stem().trim().equals(q.getStem())) { q.setStem(f.stem().trim()); changed.add("stem"); }
        if (!"JUDGE".equals(type) && f.options() != null) {
            String opts = normOptions(f.options());              // 严格解析并规范化，避免“[...] trailing”通过校验后入库报 500
            if (!sameJson(opts, q.getOptions())) { q.setOptions(opts); changed.add("options"); }
        }
        if (f.answer() != null) {
            String a = normAnswer(f.answer());
            if (!a.equals(normAnswer(q.getAnswer()))) changed.add("answer");
            q.setAnswer(a);
        }
        if (f.analysis() != null && !f.analysis().equals(q.getAnalysis() == null ? "" : q.getAnalysis())) { q.setAnalysis(f.analysis()); changed.add("analysis"); }
        if (f.difficulty() != null && !f.difficulty().equals(q.getDifficulty())) {
            if (f.difficulty() < 1 || f.difficulty() > 3) throw new DetailedBizException(ErrorCode.QGEN_EDIT_INVALID, "难度须为 1~3");
            q.setDifficulty(f.difficulty()); changed.add("difficulty");
        }
        if (f.kpId() != null && !f.kpId().equals(q.getKpId())) {
            if (kpMapper.selectById(f.kpId()) == null) throw new DetailedBizException(ErrorCode.QGEN_EDIT_INVALID, "知识点不存在");
            q.setKpId(f.kpId()); changed.add("kpId");
        }

        String err = validateManual(type, q.getStem(), q.getOptions(), q.getAnswer(), q.getScorePoints());
        if (err == null && changed.contains("stem")) {
            boolean dup = qMapper.selectList(Wrappers.<Question>lambdaQuery().eq(Question::getDeleted, 0).ne(Question::getId, q.getId()))
                    .stream().anyMatch(e -> similar(q.getStem(), e.getStem()));
            if (dup) err = "与已有题目重复";
        }
        if (err != null) throw new DetailedBizException(ErrorCode.QGEN_EDIT_INVALID, err);

        q.setReviewStatus("APPROVED"); q.setRejectReason(null);
        // 条件更新：仅当仍为 PENDING 时生效，防止与驳回/另一次审核并发时两边都成功
        int n = qMapper.update(q, Wrappers.<Question>lambdaUpdate().eq(Question::getId, q.getId()).eq(Question::getReviewStatus, "PENDING")
                .set(Question::getRejectReason, null));
        if (n == 0) throw new BizException(ErrorCode.QGEN_ALREADY_REVIEWED);
        boolean edited = !changed.isEmpty();
        jdbc.update("UPDATE question SET review_edited = ? WHERE id = ?", edited ? 1 : 0, q.getId());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", q.getId()); out.put("reviewStatus", q.getReviewStatus()); out.put("edited", edited); out.put("changedFields", changed);
        return out;
    }

    /** 人工录题校验规则（与 QuestionController.validate 相同），返回错误说明，null 表示通过 */
    String validateManual(String type, String stem, String options, String answer, String scorePoints) {
        if (stem == null || stem.isBlank()) return "题干不能为空";
        try {
            if ("SHORT".equals(type)) return scorePoints == null || om.readTree(scorePoints).size() == 0 ? "简答题须有得分要点" : null;
            if ("JUDGE".equals(type)) return "T".equals(answer) || "F".equals(answer) ? null : "判断题答案须为 T 或 F";
            if (options == null || options.isBlank()) return "选择题须有选项";
            Set<String> keys = new HashSet<>();
            JsonNode arr = strictTree(options);
            if (!arr.isArray()) return "选项格式不正确";
            for (var o : arr) {
                if (o.path("text").asText("").isBlank()) return "选项内容不能为空";
                keys.add(o.path("key").asText());
            }
            List<String> ans = answer == null || answer.isBlank() ? List.of() : List.of(answer.split(","));
            if (ans.isEmpty() || !keys.containsAll(ans)) return "答案不在选项中";
            if ("SINGLE".equals(type) && ans.size() != 1) return "单选题只能有一个答案";
            if ("MULTI".equals(type) && ans.size() < 2) return "多选题至少两个答案";
            return null;
        } catch (Exception e) { return "选项格式不正确"; }
    }

    /** 答案归一化：去空格、多选按字母排序 */
    private static String normAnswer(String a) {
        if (a == null) return "";
        String t = a.replace(" ", "").replace("，", ",");
        if (!t.contains(",")) return t;
        return Arrays.stream(t.split(",")).filter(x -> !x.isBlank()).sorted().distinct().reduce((x, y) -> x + "," + y).orElse("");
    }

    /** 严格解析 JSON：尾随内容（如 '[...] trailing'）视为格式错误 */
    private JsonNode strictTree(String json) throws java.io.IOException {
        return om.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(json);
    }

    /** 选项须为 JSON 数组，返回规范化后的字符串用于入库 */
    private String normOptions(String options) {
        try {
            JsonNode node = strictTree(options);
            if (node == null || !node.isArray()) throw new DetailedBizException(ErrorCode.QGEN_EDIT_INVALID, "选项格式不正确");
            return om.writeValueAsString(node);
        } catch (java.io.IOException e) {
            throw new DetailedBizException(ErrorCode.QGEN_EDIT_INVALID, "选项格式不正确");
        }
    }

    private boolean sameJson(String a, String b) {
        if (b == null) return a == null;
        try { return om.readTree(a).equals(om.readTree(b)); } catch (Exception e) { return false; }
    }

    /**
     * 采纳率统计：AI 题中直接通过、修改后通过、驳回、待审核的数量及驳回原因分布。
     * adoptionRate = (直接通过 + 修改后通过) / 已审核；directRate = 直接通过 / 已审核；editRate = 修改后通过 / 通过。
     */
    public Map<String, Object> stats() {
        List<Question> ai = qMapper.selectList(Wrappers.<Question>lambdaQuery().eq(Question::getSource, "AI").eq(Question::getDeleted, 0));
        long approved = ai.stream().filter(q -> "APPROVED".equals(q.getReviewStatus())).count();
        long rejected = ai.stream().filter(q -> "REJECTED".equals(q.getReviewStatus())).count();
        long edited = 0;
        try {
            Long n = jdbc.queryForObject("SELECT COUNT(*) FROM question WHERE source='AI' AND deleted=0 AND review_status='APPROVED' AND review_edited=1", Long.class);
            edited = n == null ? 0 : n;
        } catch (Exception e) { log.warn("统计修改后通过数失败（question.review_edited 字段可能未建）：{}", e.getMessage()); }
        long direct = approved - edited, reviewed = approved + rejected;
        Map<String, Long> reasons = new TreeMap<>();
        ai.stream().filter(q -> "REJECTED".equals(q.getReviewStatus()) && q.getRejectReason() != null).forEach(q -> reasons.merge(q.getRejectReason(), 1L, Long::sum));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", ai.size()); out.put("approved", approved); out.put("approvedDirect", direct); out.put("approvedEdited", edited);
        out.put("rejected", rejected); out.put("pending", ai.size() - approved - rejected);
        out.put("adoptionRate", rate(approved, reviewed)); out.put("directRate", rate(direct, reviewed));
        out.put("editedRate", rate(edited, reviewed)); out.put("rejectRate", rate(rejected, reviewed));
        out.put("editRateOfApproved", rate(edited, approved));
        out.put("rejectReasons", reasons);
        return out;
    }

    private static double rate(long a, long b) { return b == 0 ? 0 : Math.round(a * 1000.0 / b) / 10.0; }

    /** 题干二元组 Jaccard 相似度 ≥ 0.92 视为重复 */
    static boolean similar(String a, String b) {
        Set<String> x = bigrams(a), y = bigrams(b);
        Set<String> inter = new HashSet<>(x); inter.retainAll(y);
        Set<String> union = new HashSet<>(x); union.addAll(y);
        return !union.isEmpty() && (double) inter.size() / union.size() >= 0.92;
    }

    private static String norm(String s) { return s.replaceAll("[\\s\\p{Punct}，。、；：！？“”（）]", ""); }
    private static Set<String> bigrams(String s) {
        String t = norm(s); Set<String> out = new HashSet<>();
        for (int i = 0; i + 1 < t.length(); i++) out.add(t.substring(i, i + 2));
        return out;
    }
}

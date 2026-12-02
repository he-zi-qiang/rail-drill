package com.zwzl.question;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zwzl.common.BizException;
import com.zwzl.common.CurrentUser;
import com.zwzl.common.DetailedBizException;
import com.zwzl.common.ErrorCode;
import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import com.zwzl.question.entity.KnowledgePoint;
import com.zwzl.question.entity.Paper;
import com.zwzl.question.entity.Question;
import com.zwzl.question.mapper.KnowledgePointMapper;
import com.zwzl.question.mapper.PaperMapper;
import com.zwzl.question.mapper.PaperQuestionMapper;
import com.zwzl.question.mapper.QuestionMapper;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/** 题库与组卷（M6，教员） */
@RestController
@RequestMapping("/api")
@RequireRole({"INSTRUCTOR", "ADMIN"})
public class QuestionController {
    private final KnowledgePointMapper kpMapper;
    private final QuestionMapper qMapper;
    private final PaperMapper paperMapper;
    private final PaperQuestionMapper pqMapper;
    private final ObjectMapper om;

    public QuestionController(KnowledgePointMapper kpMapper, QuestionMapper qMapper, PaperMapper paperMapper, PaperQuestionMapper pqMapper, ObjectMapper om) {
        this.kpMapper = kpMapper; this.qMapper = qMapper; this.paperMapper = paperMapper; this.pqMapper = pqMapper; this.om = om;
    }

    record QuestionReq(@NotBlank @Pattern(regexp = "SINGLE|MULTI|JUDGE|SHORT") String qType, @NotBlank String stem, String options,
                       String answer, String analysis, String scorePoints, @Min(1) @Max(3) Integer difficulty, @NotNull Long kpId) {}
    record ReviewReq(@NotBlank @Pattern(regexp = "APPROVE|REJECT") String action, String rejectReason, String stem, String options, String answer, String analysis) {}
    // title 与 paper.title VARCHAR(128) 一致；分值区间在 savePaper 中统一校验并给出中文说明
    record ManualPaperReq(@NotBlank @Size(max = 128) String title, @NotEmpty List<@NotNull Long> questionIds, @NotEmpty List<@NotNull BigDecimal> scores,
                          @NotNull BigDecimal passScore, @NotNull @Min(10) Integer durationMin) {}
    record Rule(@NotBlank String qType, @Min(1) int count, Integer difficulty, @NotNull @Positive BigDecimal score) {}
    record RandomPaperReq(@NotBlank @Size(max = 128) String title, @NotEmpty List<@Valid Rule> rules, @NotNull BigDecimal passScore, @NotNull @Min(10) Integer durationMin) {}

    private static final BigDecimal MAX_ITEM_SCORE = new BigDecimal("100");
    private static final BigDecimal MAX_TOTAL_SCORE = new BigDecimal("999.99"); // paper.total_score DECIMAL(5,2) 上限

    @GetMapping("/knowledge-points")
    @RequireRole({"INSTRUCTOR", "ADMIN", "STUDENT", "TRAIN_ADMIN"})
    public R<List<KnowledgePoint>> kps() { return R.ok(kpMapper.selectList(Wrappers.<KnowledgePoint>lambdaQuery().orderByAsc(KnowledgePoint::getSort))); }

    @GetMapping("/questions")
    public R<List<Question>> list(@RequestParam(required = false) Long kpId, @RequestParam(required = false) String qType,
                                  @RequestParam(required = false) String source, @RequestParam(required = false) String reviewStatus) {
        return R.ok(qMapper.selectList(Wrappers.<Question>lambdaQuery().eq(Question::getDeleted, 0)
                .eq(kpId != null, Question::getKpId, kpId).eq(qType != null && !qType.isBlank(), Question::getQType, qType)
                .eq(source != null && !source.isBlank(), Question::getSource, source)
                .eq(reviewStatus != null && !reviewStatus.isBlank(), Question::getReviewStatus, reviewStatus)
                .orderByDesc(Question::getId)));
    }

    @PostMapping("/questions")
    public R<Map<String, Object>> create(@Valid @RequestBody QuestionReq req) {
        validate(req.qType(), req.options(), req.answer(), req.scorePoints());
        Question q = new Question();
        fill(q, req); q.setSource("MANUAL"); q.setReviewStatus("APPROVED"); q.setCreatedBy(CurrentUser.id());
        q.setCreateTime(LocalDateTime.now()); q.setDeleted(0);
        qMapper.insert(q);
        return R.ok(Map.of("id", q.getId()));
    }

    @PutMapping("/questions/{id}")
    public R<Void> update(@PathVariable long id, @Valid @RequestBody QuestionReq req) {
        Question q = get(id);
        validate(req.qType(), req.options(), req.answer(), req.scorePoints());
        fill(q, req); qMapper.updateById(q);
        return R.ok(null);
    }

    @DeleteMapping("/questions/{id}")
    public R<Void> delete(@PathVariable long id) {
        Question q = get(id); q.setDeleted(1); qMapper.updateById(q);
        return R.ok(null);
    }

    /** 审核 AI 出的题（M5 入库流程的最后一步）：通过 / 修改后通过 / 驳回 */
    @PutMapping("/questions/{id}/review")
    public R<Map<String, Object>> review(@PathVariable long id, @Valid @RequestBody ReviewReq req) {
        Question q = get(id);
        if (!"PENDING".equals(q.getReviewStatus())) throw new BizException(ErrorCode.PARAM_INVALID);
        if ("REJECT".equals(req.action())) {
            if (req.rejectReason() == null || req.rejectReason().isBlank()) throw new BizException(ErrorCode.PARAM_INVALID);
            q.setReviewStatus("REJECTED"); q.setRejectReason(req.rejectReason());
        } else {
            if (req.stem() != null) q.setStem(req.stem());
            if (req.options() != null) q.setOptions(req.options());
            if (req.answer() != null) q.setAnswer(req.answer());
            if (req.analysis() != null) q.setAnalysis(req.analysis());
            validate(q.getQType(), q.getOptions(), q.getAnswer(), q.getScorePoints());
            q.setReviewStatus("APPROVED");
        }
        qMapper.updateById(q);
        return R.ok(Map.of("id", id, "reviewStatus", q.getReviewStatus()));
    }

    @GetMapping("/papers")
    public R<List<Map<String, Object>>> papers() {
        return R.ok(paperMapper.selectList(null).stream().map(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId()); m.put("title", p.getTitle()); m.put("composeMode", p.getComposeMode()); m.put("totalScore", p.getTotalScore());
            m.put("passScore", p.getPassScore()); m.put("durationMin", p.getDurationMin()); m.put("status", p.getStatus());
            m.put("questionCount", pqMapper.list(p.getId()).size());
            return m;
        }).toList());
    }

    @PostMapping("/papers")
    @Transactional
    public R<Map<String, Object>> manualPaper(@Valid @RequestBody ManualPaperReq req) {
        if (req.questionIds().size() != req.scores().size())
            throw new DetailedBizException(ErrorCode.PARAM_INVALID, "题目数与分值数不一致");
        // 同一题重复加入会导致组卷题目重复（或主键冲突的数据库错误），需提前拦截
        if (new HashSet<>(req.questionIds()).size() != req.questionIds().size())
            throw new DetailedBizException(ErrorCode.PARAM_INVALID, "试卷中存在重复题目");
        for (Long qid : req.questionIds()) if (!"APPROVED".equals(get(qid).getReviewStatus()))
            throw new DetailedBizException(ErrorCode.PARAM_INVALID, "题目 " + qid + " 未通过审核，不能组卷");
        return R.ok(savePaper(req.title(), "MANUAL", null, req.questionIds(), req.scores(), req.passScore(), req.durationMin()));
    }

    /** 随机组卷：按题型数量 + 难度从已审核题目中抽取；题量不足直接报错并说明缺口 */
    @PostMapping("/papers/random")
    @Transactional
    public R<Map<String, Object>> randomPaper(@Valid @RequestBody RandomPaperReq req) throws Exception {
        List<Long> ids = new ArrayList<>(); List<BigDecimal> scores = new ArrayList<>();
        for (Rule r : req.rules()) {
            List<Question> pool = new ArrayList<>(qMapper.selectList(Wrappers.<Question>lambdaQuery().eq(Question::getDeleted, 0)
                    .eq(Question::getReviewStatus, "APPROVED").eq(Question::getQType, r.qType())
                    .eq(r.difficulty() != null, Question::getDifficulty, r.difficulty())));
            pool.removeIf(q -> ids.contains(q.getId()));
            if (pool.size() < r.count()) throw new BizException(ErrorCode.QUESTION_NOT_ENOUGH);
            Collections.shuffle(pool);
            pool.subList(0, r.count()).forEach(q -> { ids.add(q.getId()); scores.add(r.score()); });
        }
        return R.ok(savePaper(req.title(), "RANDOM", om.writeValueAsString(req.rules()), ids, scores, req.passScore(), req.durationMin()));
    }

    private Map<String, Object> savePaper(String title, String mode, String rule, List<Long> ids, List<BigDecimal> scores, BigDecimal pass, int minutes) {
        // 分值校验：避免超出 DECIMAL(5,2) 等导致数据库报错（10000），统一返回参数错误及原因
        for (BigDecimal sc : scores) {
            if (sc.signum() <= 0 || sc.compareTo(MAX_ITEM_SCORE) > 0)
                throw new DetailedBizException(ErrorCode.PARAM_INVALID, "每题分值须大于 0 且不超过 100");
            if (sc.stripTrailingZeros().scale() > 2) // 列为两位小数，超出会被静默舍入
                throw new DetailedBizException(ErrorCode.PARAM_INVALID, "分值最多保留两位小数");
        }
        BigDecimal total = scores.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(MAX_TOTAL_SCORE) > 0)
            throw new DetailedBizException(ErrorCode.PARAM_INVALID, "试卷总分不能超过 999.99");
        if (pass.signum() < 0 || pass.compareTo(total) > 0)
            throw new DetailedBizException(ErrorCode.PARAM_INVALID, "及格分须在 0 到总分（" + total.stripTrailingZeros().toPlainString() + "）之间");
        Paper p = new Paper();
        p.setTitle(title); p.setComposeMode(mode); p.setRuleJson(rule); p.setPassScore(pass); p.setDurationMin(minutes); p.setStatus("DRAFT");
        p.setTotalScore(total);
        paperMapper.insert(p);
        for (int i = 0; i < ids.size(); i++) pqMapper.insert(p.getId(), ids.get(i), scores.get(i), i + 1);
        return Map.of("id", p.getId(), "totalScore", p.getTotalScore(), "questionCount", ids.size());
    }

    /** 题目格式校验：单选恰 1 个答案且在选项中；多选至少 2 个；判断为 T/F；简答须有得分要点 */
    private void validate(String type, String options, String answer, String scorePoints) {
        try {
            if ("SHORT".equals(type)) {
                if (scorePoints == null || om.readTree(scorePoints).size() == 0) throw new BizException(ErrorCode.PARAM_INVALID);
                return;
            }
            if ("JUDGE".equals(type)) { if (!"T".equals(answer) && !"F".equals(answer)) throw new BizException(ErrorCode.PARAM_INVALID); return; }
            Set<String> keys = new HashSet<>();
            om.readTree(options).forEach(o -> keys.add(o.path("key").asText()));
            List<String> ans = answer == null ? List.of() : List.of(answer.split(","));
            if (!keys.containsAll(ans) || ans.isEmpty()) throw new BizException(ErrorCode.PARAM_INVALID);
            if ("SINGLE".equals(type) && ans.size() != 1) throw new BizException(ErrorCode.PARAM_INVALID);
            if ("MULTI".equals(type) && ans.size() < 2) throw new BizException(ErrorCode.PARAM_INVALID);
        } catch (BizException e) { throw e; } catch (Exception e) { throw new BizException(ErrorCode.PARAM_INVALID); }
    }

    private void fill(Question q, QuestionReq r) {
        q.setQType(r.qType()); q.setStem(r.stem()); q.setOptions(r.options()); q.setAnswer(r.answer()); q.setAnalysis(r.analysis());
        q.setScorePoints(r.scorePoints()); q.setDifficulty(r.difficulty() == null ? 1 : r.difficulty()); q.setKpId(r.kpId());
    }

    private Question get(long id) {
        Question q = qMapper.selectById(id);
        if (q == null || q.getDeleted() == 1) throw new BizException(ErrorCode.NOT_FOUND);
        return q;
    }
}

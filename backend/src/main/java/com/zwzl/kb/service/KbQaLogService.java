package com.zwzl.kb.service;

import com.zwzl.common.BizException;
import com.zwzl.common.ErrorCode;
import com.zwzl.kb.entity.KbChunk;
import com.zwzl.kb.entity.KbQaLog;
import com.zwzl.kb.mapper.KbQaLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 规章问答日志与命中率统计（UC-15）。
 * 口径：hit=最高相关度达到拒答阈值（检索到依据）；refused=直接拒答，或模型回答“未找到明确规定”且无出处标注；
 * answer_mode：AI 模型回答 / RAW 模型不可用降级展示条款原文 / REFUSE 拒答。
 */
@Service
public class KbQaLogService {
    private static final Logger log = LoggerFactory.getLogger(KbQaLogService.class);
    private final KbQaLogMapper mapper;
    private final JdbcTemplate jdbc;
    private final KbService kb;

    public KbQaLogService(KbQaLogMapper mapper, JdbcTemplate jdbc, KbService kb) { this.mapper = mapper; this.jdbc = jdbc; this.kb = kb; }

    /** 写问答日志；任何异常只记日志、返回 null，不影响问答 */
    public Long record(long userId, String question, List<KbService.Hit> hits, boolean hit, boolean refused, String mode, long costMs) {
        try {
            KbQaLog l = new KbQaLog();
            l.setUserId(userId);
            l.setQuestion(question.length() > 500 ? question.substring(0, 500) : question);
            l.setHit(hit ? 1 : 0); l.setRefused(refused ? 1 : 0); l.setAnswerMode(mode);
            if (!hits.isEmpty()) l.setTopScore(Math.round(hits.get(0).score() * 10000) / 10000.0);
            if (hit) {
                l.setTopClause(hits.get(0).chunk().getClauseCode());
                l.setChunkIds(hits.stream().map(h -> String.valueOf(h.chunk().getId())).collect(Collectors.joining(",")));
            }
            l.setCostMs((int) Math.min(Integer.MAX_VALUE, costMs));
            l.setCreateTime(LocalDateTime.now());
            mapper.insert(l);
            return l.getId();
        } catch (Exception e) {
            log.warn("写规章问答日志失败：{}", e.getMessage());
            return null;
        }
    }

    /** 用户反馈：只能对自己的提问反馈，可改判 */
    public void feedback(long logId, long userId, boolean useful) {
        KbQaLog l = mapper.selectById(logId);
        if (l == null || !Objects.equals(l.getUserId(), userId)) throw new BizException(ErrorCode.NOT_FOUND);
        KbQaLog u = new KbQaLog();
        u.setId(logId); u.setFeedback(useful ? 1 : -1); u.setFeedbackTime(LocalDateTime.now());
        mapper.updateById(u);
    }

    /** 近 days 天统计：概览、每日趋势、条款引用 Top10、未命中问题 Top20 */
    public Map<String, Object> stats(int days) {
        int d = Math.max(1, Math.min(365, days));
        LocalDate from = LocalDate.now().minusDays(d - 1L);
        LocalDateTime since = from.atStartOfDay();

        Map<String, Object> s = jdbc.queryForMap("""
                SELECT COUNT(*) total, COALESCE(SUM(hit),0) hit, COALESCE(SUM(refused),0) refused,
                       COALESCE(SUM(answer_mode='AI'),0) ai, COALESCE(SUM(answer_mode='RAW'),0) raw, COALESCE(SUM(answer_mode='REFUSE'),0) refuse,
                       COALESCE(SUM(feedback=1),0) up, COALESCE(SUM(feedback=-1),0) down, AVG(cost_ms) cost
                FROM kb_qa_log WHERE create_time >= ?""", since);
        long total = num(s.get("total")), hit = num(s.get("hit")), refused = num(s.get("refused"));
        long ai = num(s.get("ai")), raw = num(s.get("raw")), refuse = num(s.get("refuse")), up = num(s.get("up")), down = num(s.get("down"));
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("total", total);
        summary.put("hitCount", hit); summary.put("hitRate", pct(hit, total));
        summary.put("refusedCount", refused); summary.put("refuseRate", pct(refused, total));
        summary.put("aiCount", ai); summary.put("aiRate", pct(ai, total));
        summary.put("rawCount", raw); summary.put("rawRate", pct(raw, total));
        summary.put("refuseModeCount", refuse);
        summary.put("upCount", up); summary.put("downCount", down);
        summary.put("feedbackCount", up + down); summary.put("feedbackRate", pct(up + down, total));
        summary.put("goodRate", pct(up, up + down));
        summary.put("avgCostMs", s.get("cost") == null ? 0 : Math.round(((Number) s.get("cost")).doubleValue()));

        // 每日趋势：补齐没有提问的日期
        Map<String, Map<String, Object>> byDay = new HashMap<>();
        for (Map<String, Object> r : jdbc.queryForList("""
                SELECT DATE_FORMAT(create_time,'%Y-%m-%d') d, COUNT(*) total, COALESCE(SUM(hit),0) hit, COALESCE(SUM(refused),0) refused,
                       COALESCE(SUM(answer_mode='RAW'),0) raw, COALESCE(SUM(feedback=1),0) up, COALESCE(SUM(feedback=-1),0) down
                FROM kb_qa_log WHERE create_time >= ? GROUP BY DATE_FORMAT(create_time,'%Y-%m-%d')""", since))
            byDay.put(String.valueOf(r.get("d")), r);
        List<Map<String, Object>> trend = new ArrayList<>();
        for (int i = 0; i < d; i++) {
            String day = from.plusDays(i).toString();
            Map<String, Object> r = byDay.get(day);
            long t = r == null ? 0 : num(r.get("total")), h = r == null ? 0 : num(r.get("hit"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", day); m.put("total", t); m.put("hit", h);
            m.put("refused", r == null ? 0 : num(r.get("refused"))); m.put("raw", r == null ? 0 : num(r.get("raw")));
            m.put("up", r == null ? 0 : num(r.get("up"))); m.put("down", r == null ? 0 : num(r.get("down")));
            m.put("hitRate", pct(h, t));
            trend.add(m);
        }

        // 条款引用：非拒答问答中，作为首要依据的次数 + 出现在引用列表中的次数
        Map<String, long[]> clauseCnt = new HashMap<>();   // clauseCode -> [首要依据次数, 被引用次数]
        Map<Long, KbChunk> chunkById = new HashMap<>();
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT top_clause, chunk_ids FROM kb_qa_log WHERE create_time >= ? AND refused = 0 AND top_clause IS NOT NULL", since);
        Set<Long> ids = new HashSet<>();
        for (Map<String, Object> r : rows) ids.addAll(parseIds((String) r.get("chunk_ids")));
        kb.byIds(ids).forEach(c -> chunkById.put(c.getId(), c));
        for (Map<String, Object> r : rows) {
            clauseCnt.computeIfAbsent(String.valueOf(r.get("top_clause")), k -> new long[2])[0]++;
            for (Long id : new LinkedHashSet<>(parseIds((String) r.get("chunk_ids")))) {
                KbChunk c = chunkById.get(id);
                if (c != null) clauseCnt.computeIfAbsent(c.getClauseCode(), k -> new long[2])[1]++;
            }
        }
        List<Map<String, Object>> topClauses = clauseCnt.entrySet().stream()
                .sorted(Comparator.comparingLong((Map.Entry<String, long[]> e) -> -e.getValue()[0]).thenComparingLong(e -> -e.getValue()[1]))
                .limit(10).map(e -> {
                    KbChunk c = kb.byClause(e.getKey());
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("clauseCode", e.getKey());
                    m.put("articleNo", c == null ? null : c.getArticleNo());
                    m.put("content", c == null ? "（条款已不在知识库中）" : c.getContent());
                    m.put("topCount", e.getValue()[0]); m.put("citeCount", e.getValue()[1]);
                    return m;
                }).toList();

        // 未命中问题：未检索到依据或拒答，按提问次数排序，用于补充知识库
        List<Map<String, Object>> missed = jdbc.queryForList("""
                SELECT question, COUNT(*) cnt, DATE_FORMAT(MAX(create_time),'%Y-%m-%d %H:%i:%s') last_time, MAX(top_score) top_score
                FROM kb_qa_log WHERE create_time >= ? AND (hit = 0 OR refused = 1)
                GROUP BY question ORDER BY cnt DESC, MAX(create_time) DESC LIMIT 20""", since).stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("question", r.get("question")); m.put("count", num(r.get("cnt")));
            m.put("lastTime", r.get("last_time"));
            m.put("topScore", r.get("top_score") == null ? null : ((Number) r.get("top_score")).doubleValue());
            return m;
        }).toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("days", d); out.put("from", from.toString()); out.put("to", LocalDate.now().toString());
        out.put("refuseThreshold", KbService.REFUSE_THRESHOLD);
        out.put("summary", summary); out.put("trend", trend); out.put("topClauses", topClauses); out.put("missedQuestions", missed);
        return out;
    }

    private static List<Long> parseIds(String s) {
        if (s == null || s.isBlank()) return List.of();
        List<Long> out = new ArrayList<>();
        for (String p : s.split(",")) { try { out.add(Long.parseLong(p.trim())); } catch (NumberFormatException ignored) { } }
        return out;
    }

    private static long num(Object o) { return o == null ? 0 : ((Number) o).longValue(); }
    private static double pct(long a, long b) { return b == 0 ? 0 : Math.round(a * 1000.0 / b) / 10.0; }
}

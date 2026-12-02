package com.zwzl.question;

import com.zwzl.common.BizException;
import com.zwzl.common.ErrorCode;
import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/** 试卷详情（M6 手工组卷页面查看试卷题目用） */
@RestController
@RequestMapping("/api")
@RequireRole({"INSTRUCTOR", "ADMIN"})
public class PaperDetailController {
    private final JdbcTemplate jdbc;
    public PaperDetailController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping("/papers/{id}")
    public R<Map<String, Object>> detail(@PathVariable long id) {
        List<Map<String, Object>> ps = jdbc.queryForList(
                "SELECT id, title, compose_mode, rule_json, total_score, pass_score, duration_min, status FROM paper WHERE id = ?", id);
        if (ps.isEmpty()) throw new BizException(ErrorCode.NOT_FOUND);
        Map<String, Object> p = ps.get(0);
        List<Map<String, Object>> qs = jdbc.queryForList(
                "SELECT pq.sort_no sortNo, pq.score, q.id questionId, q.q_type qType, q.stem, q.options, q.answer, q.analysis, "
                        + "q.score_points scorePoints, q.difficulty, q.kp_id kpId, k.name kpName "
                        + "FROM paper_question pq JOIN question q ON q.id = pq.question_id LEFT JOIN knowledge_point k ON k.id = q.kp_id "
                        + "WHERE pq.paper_id = ? ORDER BY pq.sort_no", id);
        // 按题型汇总题数与分值
        Map<String, Map<String, Object>> byType = new LinkedHashMap<>();
        for (Map<String, Object> q : qs) {
            Map<String, Object> t = byType.computeIfAbsent(String.valueOf(q.get("qType")), k -> new LinkedHashMap<>(Map.of("qType", k, "count", 0, "score", 0.0)));
            t.put("count", (Integer) t.get("count") + 1);
            t.put("score", (Double) t.get("score") + ((Number) q.get("score")).doubleValue());
        }
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("id", p.get("id")); v.put("title", p.get("title")); v.put("composeMode", p.get("compose_mode"));
        v.put("ruleJson", p.get("rule_json") == null ? null : String.valueOf(p.get("rule_json")));
        v.put("totalScore", p.get("total_score")); v.put("passScore", p.get("pass_score"));
        v.put("durationMin", p.get("duration_min")); v.put("status", p.get("status"));
        v.put("examCount", jdbc.queryForObject("SELECT COUNT(*) FROM exam WHERE paper_id = ?", Long.class, id));
        v.put("typeSummary", new ArrayList<>(byType.values()));
        v.put("questions", qs);
        return R.ok(v);
    }
}

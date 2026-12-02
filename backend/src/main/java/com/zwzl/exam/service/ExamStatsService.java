package com.zwzl.exam.service;

import com.zwzl.common.BizException;
import com.zwzl.common.ErrorCode;
import com.zwzl.common.auth.LoginUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** 考试成绩统计（UC-13）：教员、培训管理员看全部，部门主管只看本部门考生 */
@Service
public class ExamStatsService {
    /** 已交卷（含待复核）的答卷状态，算作“实考” */
    private static final String DONE = "('SUBMITTED','REVIEWING','GRADED')";
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final String[] BUCKETS = {"0-59", "60-69", "70-79", "80-89", "90-100"};
    private final JdbcTemplate jdbc;

    public ExamStatsService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** 数据范围：部门主管限定本部门，返回 null 表示不限 */
    private Long scopeDept(LoginUser me) {
        boolean all = me.hasRole("INSTRUCTOR") || me.hasRole("TRAIN_ADMIN") || me.hasRole("ADMIN");
        if (all) return null;
        if (me.hasRole("DEPT_LEADER")) return me.deptId() == null ? -1L : me.deptId();
        throw new BizException(ErrorCode.FORBIDDEN);
    }

    /** 考试列表 + 范围内的应考/实考/及格人数，供统计页选择考试 */
    public List<Map<String, Object>> exams(LoginUser me) {
        Long dept = scopeDept(me);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> e : jdbc.queryForList("SELECT id, title, start_time, end_time, status, pass_score, parent_exam_id FROM exam ORDER BY id DESC")) {
            long id = ((Number) e.get("id")).longValue();
            List<Map<String, Object>> rows = examinees(id, dept);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", id); m.put("title", e.get("title"));
            m.put("startTime", ts(e.get("start_time"))); m.put("endTime", ts(e.get("end_time")));
            m.put("status", e.get("status")); m.put("passScore", e.get("pass_score")); m.put("parentExamId", e.get("parent_exam_id"));
            m.put("expected", rows.size());
            m.put("actual", rows.stream().filter(this::attended).count());
            m.put("passed", rows.stream().filter(r -> num(r.get("passed")) == 1).count());
            out.add(m);
        }
        return out;
    }

    public Map<String, Object> stats(LoginUser me, long examId) {
        Long dept = scopeDept(me);
        List<Map<String, Object>> exam = jdbc.queryForList(
                "SELECT e.id, e.title, e.status, e.pass_score, e.paper_id, e.parent_exam_id, e.start_time, e.end_time, p.title paper_title, p.total_score "
                        + "FROM exam e JOIN paper p ON p.id = e.paper_id WHERE e.id = ?", examId);
        if (exam.isEmpty()) throw new BizException(ErrorCode.NOT_FOUND);
        Map<String, Object> e = exam.get(0);
        double total = dbl(e.get("total_score"));
        if (total <= 0) total = 100;

        List<Map<String, Object>> rows = examinees(examId, dept);
        List<Map<String, Object>> attended = rows.stream().filter(this::attended).toList();
        List<Double> scores = rows.stream().filter(r -> r.get("total_score") != null).map(r -> dbl(r.get("total_score"))).toList();
        long passed = rows.stream().filter(r -> num(r.get("passed")) == 1).count();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("expected", rows.size());
        summary.put("actual", attended.size());
        summary.put("absent", rows.size() - attended.size());
        summary.put("scored", scores.size());
        summary.put("passed", passed);
        summary.put("passRate", attended.isEmpty() ? 0 : round1(passed * 100.0 / attended.size()));
        summary.put("avg", scores.isEmpty() ? null : round1(scores.stream().mapToDouble(Double::doubleValue).average().orElse(0)));
        summary.put("max", scores.isEmpty() ? null : round1(scores.stream().mapToDouble(Double::doubleValue).max().orElse(0)));
        summary.put("min", scores.isEmpty() ? null : round1(scores.stream().mapToDouble(Double::doubleValue).min().orElse(0)));

        // 分数段：按得分占试卷总分的百分比归段（试卷满分非 100 时也适用）
        int[] cnt = new int[BUCKETS.length];
        for (double s : scores) {
            double pct = s * 100 / total;
            int i = pct < 60 ? 0 : pct < 70 ? 1 : pct < 80 ? 2 : pct < 90 ? 3 : 4;
            cnt[i]++;
        }
        List<Map<String, Object>> dist = new ArrayList<>();
        for (int i = 0; i < BUCKETS.length; i++) dist.add(Map.of("range", BUCKETS[i], "count", cnt[i]));

        Map<String, Object> v = new LinkedHashMap<>();
        v.put("examId", examId); v.put("title", e.get("title")); v.put("status", e.get("status"));
        v.put("scorePublished", "SCORE_PUBLISHED".equals(e.get("status")));
        v.put("passScore", e.get("pass_score")); v.put("paperTitle", e.get("paper_title")); v.put("paperTotal", e.get("total_score"));
        v.put("parentExamId", e.get("parent_exam_id"));
        v.put("startTime", ts(e.get("start_time"))); v.put("endTime", ts(e.get("end_time")));
        v.put("deptScoped", dept != null);
        v.put("summary", summary);
        v.put("distribution", dist);
        v.put("questions", questions(examId, ((Number) e.get("paper_id")).longValue(), dept));
        v.put("depts", depts(rows));
        v.put("students", rows.stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("userId", r.get("user_id")); m.put("name", r.get("real_name")); m.put("dept", r.get("dept_name"));
            m.put("status", r.get("status") == null ? "NOT_STARTED" : r.get("status"));
            m.put("totalScore", r.get("total_score")); m.put("passed", r.get("passed")); m.put("published", r.get("published"));
            return m;
        }).toList());
        return v;
    }

    /** 应考名单 = 考生名单 ∪ 有答卷的人（演示数据中有只建答卷未建名单的考试） */
    private List<Map<String, Object>> examinees(long examId, Long dept) {
        String sql = "SELECT u.id user_id, u.real_name, u.dept_id, COALESCE(d.dept_name, '未分配') dept_name, r.status, r.total_score, r.passed, r.published "
                + "FROM (SELECT user_id FROM exam_candidate WHERE exam_id = ? UNION SELECT user_id FROM exam_record WHERE exam_id = ?) s "
                + "JOIN sys_user u ON u.id = s.user_id LEFT JOIN sys_dept d ON d.id = u.dept_id "
                + "LEFT JOIN exam_record r ON r.exam_id = ? AND r.user_id = u.id"
                + (dept == null ? "" : " WHERE u.dept_id = ?") + " ORDER BY u.dept_id, u.id";
        return dept == null ? jdbc.queryForList(sql, examId, examId, examId) : jdbc.queryForList(sql, examId, examId, examId, dept);
    }

    /** 每题正确率：客观题 = 答对人数 / 作答人数；简答题 = 平均得分 / 该题分值 */
    private List<Map<String, Object>> questions(long examId, long paperId, Long dept) {
        String sql = "SELECT pq.question_id, pq.score full_score, pq.sort_no, q.q_type, q.stem, a.answered, a.correct, a.avg_score "
                + "FROM paper_question pq JOIN question q ON q.id = pq.question_id LEFT JOIN ("
                + "  SELECT ad.question_id, COUNT(*) answered, SUM(COALESCE(ad.is_correct, 0)) correct, AVG(COALESCE(ad.final_score, ad.ai_score)) avg_score "
                + "  FROM answer_detail ad JOIN exam_record r ON r.id = ad.record_id JOIN sys_user u ON u.id = r.user_id "
                + "  WHERE r.exam_id = ? AND r.status IN " + DONE + (dept == null ? "" : " AND u.dept_id = ?")
                + "  GROUP BY ad.question_id) a ON a.question_id = pq.question_id "
                + "WHERE pq.paper_id = ? ORDER BY pq.sort_no";
        List<Map<String, Object>> rows = dept == null ? jdbc.queryForList(sql, examId, paperId) : jdbc.queryForList(sql, examId, dept, paperId);
        return rows.stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            String type = String.valueOf(r.get("q_type"));
            long answered = num(r.get("answered"));
            double full = dbl(r.get("full_score"));
            m.put("questionId", r.get("question_id")); m.put("sortNo", r.get("sort_no")); m.put("qType", type);
            m.put("stem", r.get("stem")); m.put("score", r.get("full_score")); m.put("answered", answered);
            if ("SHORT".equals(type)) {
                Double avg = r.get("avg_score") == null ? null : round1(dbl(r.get("avg_score")));
                m.put("avgScore", avg); m.put("correct", null);
                m.put("rate", avg == null || full <= 0 ? null : round1(avg * 100 / full));
                m.put("rateType", "得分率");
            } else {
                long correct = num(r.get("correct"));
                m.put("avgScore", null); m.put("correct", correct);
                m.put("rate", answered == 0 ? null : round1(correct * 100.0 / answered));
                m.put("rateType", "正确率");
            }
            return m;
        }).toList();
    }

    /** 按车站（部门）汇总 */
    private List<Map<String, Object>> depts(List<Map<String, Object>> rows) {
        Map<String, List<Map<String, Object>>> g = new LinkedHashMap<>();
        rows.forEach(r -> g.computeIfAbsent(String.valueOf(r.get("dept_name")), k -> new ArrayList<>()).add(r));
        List<Map<String, Object>> out = new ArrayList<>();
        g.forEach((name, list) -> {
            long actual = list.stream().filter(this::attended).count();
            long passed = list.stream().filter(r -> num(r.get("passed")) == 1).count();
            List<Double> sc = list.stream().filter(r -> r.get("total_score") != null).map(r -> dbl(r.get("total_score"))).toList();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("deptId", list.get(0).get("dept_id")); m.put("dept", name);
            m.put("expected", list.size()); m.put("actual", actual); m.put("absent", list.size() - actual); m.put("passed", passed);
            m.put("passRate", actual == 0 ? 0 : round1(passed * 100.0 / actual));
            m.put("avg", sc.isEmpty() ? null : round1(sc.stream().mapToDouble(Double::doubleValue).average().orElse(0)));
            m.put("max", sc.isEmpty() ? null : round1(sc.stream().mapToDouble(Double::doubleValue).max().orElse(0)));
            m.put("min", sc.isEmpty() ? null : round1(sc.stream().mapToDouble(Double::doubleValue).min().orElse(0)));
            out.add(m);
        });
        return out;
    }

    private boolean attended(Map<String, Object> r) {
        Object s = r.get("status");
        return s != null && DONE.contains("'" + s + "'");
    }
    private static long num(Object o) {
        if (o instanceof Boolean b) return b ? 1 : 0;
        return o == null ? 0 : ((Number) o).longValue();
    }
    private static double dbl(Object o) { return o == null ? 0 : ((Number) o).doubleValue(); }
    private static double round1(double d) { return BigDecimal.valueOf(d).setScale(1, RoundingMode.HALF_UP).doubleValue(); }
    private static String ts(Object o) {
        if (o instanceof LocalDateTime t) return t.format(TS);
        if (o instanceof Timestamp t) return t.toLocalDateTime().format(TS);
        return o == null ? null : String.valueOf(o);
    }
}

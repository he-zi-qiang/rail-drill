package com.zwzl.practice.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zwzl.common.BizException;
import com.zwzl.common.ErrorCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** UC-26 题库练习与错题本（学员） */
@Service
public class PracticeService {
    /** 练习中连续答对该次数后自动标记已掌握 */
    private static final int MASTER_STREAK = 2;
    private static final Pattern CLAUSE_NO = Pattern.compile("(\\d+\\.\\d+)");
    private static final Set<String> Q_TYPES = Set.of("SINGLE", "MULTI", "JUDGE", "SHORT");

    /**
     * 考试锁定题：本人作答中（ANSWERING）答卷的题目，以及本人在名单内、考试进行中（ONGOING）且尚未交卷的试卷题目。
     * 练习抽题/判分须排除这些题，防止考试中借练习接口拿到答案与得分要点。两个 ? 均为本人 user_id。
     */
    private static final String EXAM_LOCKED_QIDS =
            "SELECT d.question_id FROM answer_detail d JOIN exam_record r ON d.record_id=r.id WHERE r.user_id=? AND r.status='ANSWERING' " +
            "UNION SELECT pq.question_id FROM exam e JOIN exam_candidate c ON c.exam_id=e.id JOIN paper_question pq ON pq.paper_id=e.paper_id " +
            "WHERE e.status='ONGOING' AND c.user_id=? AND NOT EXISTS (SELECT 1 FROM exam_record r2 WHERE r2.exam_id=e.id AND r2.user_id=c.user_id " +
            "AND r2.status NOT IN ('NOT_STARTED','ANSWERING'))";

    private final JdbcTemplate jdbc;
    private final ObjectMapper om;
    /** 考试错题同步按“每条明细一个短事务”执行，不依赖 this 自调用的 @Transactional（自调用不经代理，注解不生效） */
    private final TransactionTemplate tx;

    public PracticeService(JdbcTemplate jdbc, ObjectMapper om, PlatformTransactionManager tm) {
        this.jdbc = jdbc; this.om = om; this.tx = new TransactionTemplate(tm);
    }

    // ---------- 知识点 ----------
    public List<Map<String, Object>> knowledgePoints(long uid) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT k.id, k.parent_id parentId, k.name, k.sort, " +
                "(SELECT COUNT(*) FROM question q WHERE q.kp_id=k.id AND q.review_status='APPROVED' AND q.deleted=0) available, " +
                "(SELECT COUNT(DISTINCT p.question_id) FROM practice_record p JOIN question q ON p.question_id=q.id WHERE q.kp_id=k.id AND p.user_id=?) practiced, " +
                "(SELECT COUNT(p.correct) FROM practice_record p JOIN question q ON p.question_id=q.id WHERE q.kp_id=k.id AND p.user_id=?) judged, " +
                "(SELECT COUNT(*) FROM practice_record p JOIN question q ON p.question_id=q.id WHERE q.kp_id=k.id AND p.user_id=? AND p.correct=1) rightCnt " +
                "FROM knowledge_point k ORDER BY k.parent_id, k.sort, k.id", uid, uid, uid);
        Map<Long, String> names = new HashMap<>();
        Map<Long, long[]> sum = new HashMap<>();                 // id -> {可练, 已练, 判分数, 答对数}，父节点累加子节点（抽题时也包含子知识点）
        for (Map<String, Object> r : rows) {
            long id = num(r.get("id"));
            names.put(id, String.valueOf(r.get("name")));
            sum.put(id, new long[]{num(r.get("available")), num(r.get("practiced")), num(r.get("judged")), num(r.get("rightCnt"))});
        }
        for (Map<String, Object> r : rows) {
            long[] p = sum.get(num(r.get("parentId")));
            if (p == null) continue;
            p[0] += num(r.get("available")); p[1] += num(r.get("practiced")); p[2] += num(r.get("judged")); p[3] += num(r.get("rightCnt"));
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            long id = num(r.get("id")), parentId = num(r.get("parentId"));
            long[] s = sum.get(id);
            m.put("id", id); m.put("parentId", parentId); m.put("parentName", names.get(parentId));
            m.put("name", r.get("name")); m.put("available", s[0]); m.put("practiced", s[1]);
            m.put("correctRate", s[2] == 0 ? null : Math.round(s[3] * 1000.0 / s[2]) / 10.0);
            out.add(m);
        }
        return out;
    }

    // ---------- 抽题 ----------
    public Map<String, Object> createSession(long uid, Long kpId, String qType, Integer count, String mode) {
        int n = count == null ? 10 : Math.max(1, Math.min(50, count));
        if (qType != null && !qType.isBlank() && !Q_TYPES.contains(qType)) throw new BizException(ErrorCode.PARAM_INVALID);
        boolean wrongMode = "WRONG".equalsIgnoreCase(mode);
        StringBuilder sql = new StringBuilder();
        List<Object> args = new ArrayList<>();
        if (wrongMode) {
            syncExamWrong(uid);
            sql.append("SELECT q.id FROM wrong_book w JOIN question q ON w.question_id=q.id WHERE w.user_id=? AND w.mastered=0 AND w.removed=0 AND q.deleted=0");
            args.add(uid);
        } else {
            sql.append("SELECT q.id FROM question q WHERE q.review_status='APPROVED' AND q.deleted=0");
        }
        // 普通与错题模式都排除本人考试锁定题
        sql.append(" AND q.id NOT IN (").append(EXAM_LOCKED_QIDS).append(")"); args.add(uid); args.add(uid);
        if (kpId != null) { sql.append(" AND q.kp_id IN (SELECT id FROM knowledge_point WHERE id=? OR parent_id=?)"); args.add(kpId); args.add(kpId); }
        if (qType != null && !qType.isBlank()) { sql.append(" AND q.q_type=?"); args.add(qType); }
        sql.append(" ORDER BY RAND() LIMIT ").append(n);
        List<Long> ids = jdbc.queryForList(sql.toString(), Long.class, args.toArray());
        if (ids.isEmpty()) throw new BizException(wrongMode ? ErrorCode.PRACTICE_WRONG_BOOK_EMPTY : ErrorCode.PRACTICE_NO_QUESTION);
        Map<Long, Map<String, Object>> byId = new HashMap<>();
        for (Map<String, Object> q : questionsByIds(ids)) byId.put(num(q.get("id")), q);
        List<Map<String, Object>> questions = new ArrayList<>();
        for (Long id : ids) {                                   // 保持随机顺序；不返回答案与解析
            Map<String, Object> q = byId.get(id);
            if (q == null) continue;
            Map<String, Object> v = new LinkedHashMap<>();
            v.put("id", id); v.put("qType", q.get("q_type")); v.put("stem", q.get("stem"));
            v.put("options", parseOptions(q.get("options"))); v.put("difficulty", q.get("difficulty"));
            v.put("kpId", q.get("kp_id")); v.put("kpName", q.get("kp_name"));
            questions.add(v);
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("sessionId", UUID.randomUUID().toString().replace("-", ""));
        res.put("mode", wrongMode ? "WRONG" : "NORMAL");
        res.put("questions", questions);
        return res;
    }

    // ---------- 即时判分 ----------
    @Transactional
    public Map<String, Object> answer(long uid, long questionId, String answer, String sessionId) {
        List<Map<String, Object>> qs = questionsByIds(List.of(questionId));
        if (qs.isEmpty()) throw new BizException(ErrorCode.PRACTICE_QUESTION_UNAVAILABLE);
        Map<String, Object> q = qs.get(0);
        // 考试锁定题不允许练习判分，否则会返回本场试卷的答案与得分要点
        if (examLocked(uid, questionId)) throw new BizException(ErrorCode.PRACTICE_QUESTION_UNAVAILABLE);
        // 错题本里的题允许重做；否则必须是已审核题目
        if (!"APPROVED".equals(q.get("review_status"))
                && n("SELECT COUNT(*) FROM wrong_book WHERE user_id=? AND question_id=?", uid, questionId) == 0)
            throw new BizException(ErrorCode.PRACTICE_QUESTION_UNAVAILABLE);
        String qType = String.valueOf(q.get("q_type"));
        boolean shortQ = "SHORT".equals(qType);
        String ans = answer == null ? "" : answer.trim();
        if (ans.length() > 2000) ans = ans.substring(0, 2000);
        if (!shortQ && ans.isEmpty()) throw new BizException(ErrorCode.PARAM_INVALID);
        String sid = sessionId == null || sessionId.length() > 32 ? null : sessionId;

        Boolean correct = shortQ ? null : normalize(ans).equals(normalize(str(q.get("answer"))));   // 与考试客观题判分规则一致
        jdbc.update("INSERT INTO practice_record (user_id, question_id, session_id, answer, correct) VALUES (?,?,?,?,?)",
                uid, questionId, sid, ans, correct == null ? null : (correct ? 1 : 0));

        if (Boolean.FALSE.equals(correct)) {
            jdbc.update("INSERT INTO wrong_book (user_id, question_id, wrong_count, last_wrong_time, last_wrong_answer, source, mastered, right_streak, removed) " +
                    "VALUES (?,?,1,NOW(),?,'PRACTICE',0,0,0) ON DUPLICATE KEY UPDATE wrong_count=wrong_count+1, last_wrong_time=NOW(), " +
                    "last_wrong_answer=?, source='PRACTICE', mastered=0, right_streak=0, removed=0", uid, questionId, ans, ans);
        } else if (Boolean.TRUE.equals(correct)) {
            // mastered 放在前面，两种数据库都按旧的 right_streak 计算
            jdbc.update("UPDATE wrong_book SET mastered=IF(right_streak+1>=?,1,0), right_streak=right_streak+1 " +
                    "WHERE user_id=? AND question_id=? AND mastered=0 AND removed=0", MASTER_STREAK, uid, questionId);
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("questionId", questionId); res.put("qType", qType);
        res.put("correct", correct);
        res.put("myAnswer", ans);
        res.put("rightAnswer", shortQ ? null : q.get("answer"));
        res.put("analysis", q.get("analysis"));
        if (shortQ) res.put("scorePoints", parseJson(q.get("score_points")));
        List<Map<String, Object>> basis = basis(q);
        res.put("clauseCode", basis.isEmpty() ? null : basis.get(0).get("clauseCode"));
        res.put("basis", basis);
        res.put("sourceQuote", q.get("source_quote"));
        List<Map<String, Object>> wb = jdbc.queryForList("SELECT wrong_count, mastered, right_streak, removed FROM wrong_book WHERE user_id=? AND question_id=?", uid, questionId);
        if (wb.isEmpty() || num(wb.get(0).get("removed")) == 1) res.put("wrongBook", null);
        else res.put("wrongBook", Map.of("wrongCount", num(wb.get(0).get("wrong_count")), "mastered", num(wb.get(0).get("mastered")) == 1,
                "rightStreak", num(wb.get(0).get("right_streak")), "masterStreak", MASTER_STREAK));
        return res;
    }

    // ---------- 错题本 ----------
    public List<Map<String, Object>> wrongBook(long uid, Long kpId, Integer mastered) {
        syncExamWrong(uid);
        StringBuilder sql = new StringBuilder(
                "SELECT w.id, w.question_id, w.wrong_count, DATE_FORMAT(w.last_wrong_time,'%Y-%m-%d %H:%i:%s') last_wrong_time, w.last_wrong_answer, " +
                "w.source, w.mastered, w.right_streak, q.q_type, q.stem, q.options, q.answer, q.analysis, q.score_points, q.kp_id, k.name kp_name " +
                "FROM wrong_book w JOIN question q ON w.question_id=q.id LEFT JOIN knowledge_point k ON q.kp_id=k.id " +
                "WHERE w.user_id=? AND w.removed=0 AND q.deleted=0");
        List<Object> args = new ArrayList<>(List.of(uid));
        if (kpId != null) { sql.append(" AND q.kp_id IN (SELECT id FROM knowledge_point WHERE id=? OR parent_id=?)"); args.add(kpId); args.add(kpId); }
        if (mastered != null) { sql.append(" AND w.mastered=?"); args.add(mastered == 1 ? 1 : 0); }
        sql.append(" ORDER BY w.mastered, w.last_wrong_time DESC, w.id DESC");
        List<Map<String, Object>> out = new ArrayList<>();
        Set<Long> locked = new HashSet<>(jdbc.queryForList(EXAM_LOCKED_QIDS, Long.class, uid, uid));
        for (Map<String, Object> r : jdbc.queryForList(sql.toString(), args.toArray())) {
            Map<String, Object> m = new LinkedHashMap<>();
            long qid = num(r.get("question_id"));
            boolean lk = locked.contains(qid);                  // 考试锁定题：错题本中同样隐藏正确答案与解析
            m.put("id", num(r.get("id"))); m.put("questionId", qid);
            m.put("qType", r.get("q_type")); m.put("stem", r.get("stem")); m.put("options", parseOptions(r.get("options")));
            m.put("myAnswer", r.get("last_wrong_answer")); m.put("rightAnswer", lk ? null : r.get("answer")); m.put("analysis", lk ? null : r.get("analysis"));
            m.put("kpId", r.get("kp_id")); m.put("kpName", r.get("kp_name"));
            m.put("wrongCount", num(r.get("wrong_count"))); m.put("lastWrongTime", r.get("last_wrong_time"));
            m.put("source", r.get("source")); m.put("mastered", num(r.get("mastered")) == 1); m.put("rightStreak", num(r.get("right_streak")));
            out.add(m);
        }
        return out;
    }

    public Map<String, Object> setMastered(long uid, long id, boolean mastered) {
        int c = jdbc.update("UPDATE wrong_book SET mastered=?, right_streak=? WHERE id=? AND user_id=? AND removed=0",
                mastered ? 1 : 0, mastered ? MASTER_STREAK : 0, id, uid);
        if (c == 0) throw new BizException(ErrorCode.NOT_FOUND);
        return Map.of("id", id, "mastered", mastered);
    }

    /** 移出错题本：软删除，之后再答错或有新的考试错题时重新进入 */
    public Map<String, Object> remove(long uid, long id) {
        int c = jdbc.update("UPDATE wrong_book SET removed=1 WHERE id=? AND user_id=? AND removed=0", id, uid);
        if (c == 0) throw new BizException(ErrorCode.NOT_FOUND);
        return Map.of("id", id, "removed", true);
    }

    /**
     * 把本人已发布成绩的答卷中答错的客观题汇入错题本。
     * 幂等：每条明细先 INSERT IGNORE 到 wrong_book_exam_sync（主键 detail_id），插入成功才累加错题本，
     * 不依赖明细 id 顺序（成绩发布顺序可能与 id 相反），并发同步时同一明细也只会被一方计入。
     * 每条明细一个短事务，锁范围小，避免多次 /sync 并发时互相死锁。
     */
    public Map<String, Object> syncExamWrong(long uid) {
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT d.id did, d.question_id qid, d.user_answer ans, COALESCE(r.submit_at, NOW()) t FROM answer_detail d " +
                "JOIN exam_record r ON d.record_id=r.id JOIN question q ON q.id=d.question_id " +
                "WHERE r.user_id=? AND r.published=1 AND d.is_correct=0 AND q.q_type<>'SHORT' AND q.deleted=0 " +
                "AND NOT EXISTS (SELECT 1 FROM wrong_book_exam_sync s WHERE s.detail_id=d.id) ORDER BY d.id", uid);
        int[] cnt = {0, 0};                                      // {新增, 累加}
        for (Map<String, Object> r : rows) {
            long did = num(r.get("did")), qid = num(r.get("qid"));
            Object t = r.get("t"), ans = r.get("ans");
            tx.executeWithoutResult(st -> {
                if (jdbc.update("INSERT IGNORE INTO wrong_book_exam_sync (detail_id, user_id) VALUES (?,?)", did, uid) != 1) return;   // 已汇入过
                // 答案/来源仅在本次更晚时覆盖；这两项写在 last_wrong_time 之前，按旧的 last_wrong_time 比较
                int c = jdbc.update("INSERT INTO wrong_book (user_id, question_id, wrong_count, last_wrong_time, last_wrong_answer, source, mastered, right_streak, removed) " +
                        "VALUES (?,?,1,?,?,'EXAM',0,0,0) ON DUPLICATE KEY UPDATE wrong_count=wrong_count+1, " +
                        "last_wrong_answer=IF(?>=last_wrong_time, ?, last_wrong_answer), source=IF(?>=last_wrong_time, 'EXAM', source), " +
                        "last_wrong_time=GREATEST(last_wrong_time, ?), mastered=0, right_streak=0, removed=0",
                        uid, qid, t, ans, t, ans, t, t);
                if (c == 1) cnt[0]++; else cnt[1]++;            // 1 为新插入，2 为更新已有行
            });
        }
        return Map.of("added", cnt[0], "updated", cnt[1]);
    }

    private boolean examLocked(long uid, long questionId) {
        return n("SELECT COUNT(*) FROM (" + EXAM_LOCKED_QIDS + ") x WHERE x.question_id=?", uid, uid, questionId) > 0;
    }

    // ---------- 统计 ----------
    public Map<String, Object> stats(long uid) {
        syncExamWrong(uid);
        long total = n("SELECT COUNT(*) FROM practice_record WHERE user_id=?", uid);
        long judged = n("SELECT COUNT(correct) FROM practice_record WHERE user_id=?", uid);
        long right = n("SELECT COUNT(*) FROM practice_record WHERE user_id=? AND correct=1", uid);
        long questions = n("SELECT COUNT(DISTINCT question_id) FROM practice_record WHERE user_id=?", uid);
        long wrong = n("SELECT COUNT(*) FROM wrong_book w JOIN question q ON w.question_id=q.id WHERE w.user_id=? AND w.removed=0 AND w.mastered=0 AND q.deleted=0", uid);
        long mastered = n("SELECT COUNT(*) FROM wrong_book w JOIN question q ON w.question_id=q.id WHERE w.user_id=? AND w.removed=0 AND w.mastered=1 AND q.deleted=0", uid);
        Map<String, long[]> byDay = new HashMap<>();
        for (Map<String, Object> r : jdbc.queryForList(
                "SELECT DATE_FORMAT(create_time,'%Y-%m-%d') d, COUNT(*) c, SUM(CASE WHEN correct=1 THEN 1 ELSE 0 END) ok FROM practice_record " +
                "WHERE user_id=? AND create_time >= DATE_SUB(CURDATE(), INTERVAL 6 DAY) GROUP BY DATE_FORMAT(create_time,'%Y-%m-%d')", uid))
            byDay.put(String.valueOf(r.get("d")), new long[]{num(r.get("c")), num(r.get("ok"))});
        List<Map<String, Object>> daily = new ArrayList<>();
        DateTimeFormatter f = DateTimeFormatter.ISO_LOCAL_DATE;
        for (int i = 6; i >= 0; i--) {                                   // 补齐没有练习的日期
            String d = LocalDate.now().minusDays(i).format(f);
            long[] v = byDay.getOrDefault(d, new long[]{0, 0});
            daily.add(Map.of("date", d, "count", v[0], "correct", v[1]));
        }
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("total", total); res.put("questions", questions);
        res.put("judged", judged); res.put("correct", right);
        res.put("correctRate", judged == 0 ? null : Math.round(right * 1000.0 / judged) / 10.0);
        res.put("wrongCount", wrong); res.put("masteredCount", mastered);
        res.put("daily", daily);
        return res;
    }

    // ---------- 工具 ----------
    private List<Map<String, Object>> questionsByIds(List<Long> ids) {
        String in = String.join(",", Collections.nCopies(ids.size(), "?"));
        return jdbc.queryForList("SELECT q.*, k.name kp_name FROM question q LEFT JOIN knowledge_point k ON q.kp_id=k.id WHERE q.deleted=0 AND q.id IN (" + in + ")", ids.toArray());
    }

    /** 依据条款：优先取题目来源切片；否则从解析中的条号（如“3.1 条”）在本知识点关联的切片里匹配 */
    private List<Map<String, Object>> basis(Map<String, Object> q) {
        List<Map<String, Object>> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        if (q.get("source_chunk_id") != null)
            for (Map<String, Object> c : jdbc.queryForList("SELECT clause_code, content FROM kb_chunk WHERE id=?", q.get("source_chunk_id")))
                if (seen.add(String.valueOf(c.get("clause_code")))) out.add(clause(c));
        String analysis = str(q.get("analysis"));
        if (analysis.isEmpty()) return out;
        List<String> nos = new ArrayList<>();
        Matcher m = CLAUSE_NO.matcher(analysis);
        while (m.find()) nos.add(m.group(1));
        if (nos.isEmpty()) return out;
        List<Map<String, Object>> chunks = q.get("kp_id") == null ? List.of() : jdbc.queryForList(
                "SELECT c.clause_code, c.article_no, c.content FROM kp_chunk kc JOIN kb_chunk c ON kc.chunk_id=c.id WHERE kc.kp_id=?", q.get("kp_id"));
        for (String no : nos) {
            boolean hit = false;
            for (Map<String, Object> c : chunks)
                if (no.equals(str(c.get("article_no")))) { hit = true; if (seen.add(String.valueOf(c.get("clause_code")))) out.add(clause(c)); }
            if (!hit) {                                          // 知识点未关联切片时，全库条号唯一才采用
                List<Map<String, Object>> all = jdbc.queryForList("SELECT clause_code, content FROM kb_chunk WHERE article_no=? LIMIT 2", no);
                if (all.size() == 1 && seen.add(String.valueOf(all.get(0).get("clause_code")))) out.add(clause(all.get(0)));
            }
        }
        return out;
    }
    private Map<String, Object> clause(Map<String, Object> c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("clauseCode", c.get("clause_code")); m.put("content", c.get("content"));
        return m;
    }

    private List<Map<String, String>> parseOptions(Object json) {
        if (json == null) return List.of();
        try {
            List<Map<String, String>> list = new ArrayList<>();
            for (JsonNode o : om.readTree(String.valueOf(json))) list.add(Map.of("key", o.path("key").asText(), "text", o.path("text").asText()));
            return list;
        } catch (Exception e) { return List.of(); }
    }
    private Object parseJson(Object json) {
        if (json == null) return null;
        try { return om.readTree(String.valueOf(json)); } catch (Exception e) { return null; }
    }

    /** 与 ExamService.normalize 相同：去空格、转大写、多选按字母排序 */
    static String normalize(String a) {
        if (a == null) return "";
        String[] parts = a.replace(" ", "").toUpperCase().split(",");
        Arrays.sort(parts);
        return String.join(",", parts);
    }
    private long n(String sql, Object... args) { Long v = jdbc.queryForObject(sql, Long.class, args); return v == null ? 0 : v; }
    private static long num(Object o) {
        if (o == null) return 0;
        if (o instanceof Boolean b) return b ? 1 : 0;           // 个别驱动把 TINYINT 映射为 Boolean
        return ((Number) o).longValue();
    }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o); }
}

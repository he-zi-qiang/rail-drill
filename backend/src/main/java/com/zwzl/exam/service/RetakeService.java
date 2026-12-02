package com.zwzl.exam.service;

import com.zwzl.common.BizException;
import com.zwzl.common.DetailedBizException;
import com.zwzl.common.ErrorCode;
import com.zwzl.exam.entity.Exam;
import com.zwzl.exam.mapper.ExamCandidateMapper;
import com.zwzl.exam.mapper.ExamMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 补考（UC-19）：原考试成绩发布后，为不及格或缺考的考生建一场补考。
 * 及格判定沿用现有阅卷逻辑：exam_record.passed（总分 >= exam.pass_score，发布考试时未填则取试卷及格线）。
 * 补考沿用原考试的试卷、及格线、切屏上限与培训计划，parent_exam_id 指向原考试。
 */
@Service
public class RetakeService {
    private final JdbcTemplate jdbc;
    private final ExamMapper examMapper;
    private final ExamCandidateMapper candidateMapper;

    public RetakeService(JdbcTemplate jdbc, ExamMapper examMapper, ExamCandidateMapper candidateMapper) {
        this.jdbc = jdbc; this.examMapper = examMapper; this.candidateMapper = candidateMapper;
    }

    /** 预览补考名单：reason = FAIL 不及格 / ABSENT 缺考；已在本考试某场补考名单中的人不再列入 */
    public Map<String, Object> preview(long examId) {
        Exam e = exam(examId);
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("examId", examId); v.put("title", e.getTitle()); v.put("passScore", e.getPassScore());
        v.put("scorePublished", "SCORE_PUBLISHED".equals(e.getStatus()));
        v.put("candidates", candidates(examId));
        v.put("retakes", jdbc.queryForList("SELECT e.id, e.title, e.status, (SELECT COUNT(*) FROM exam_candidate c WHERE c.exam_id = e.id) candidates "
                + "FROM exam e WHERE e.parent_exam_id = ? ORDER BY e.id", examId));
        return v;
    }

    @Transactional
    public Map<String, Object> create(long teacherId, long examId, String title, LocalDateTime start, LocalDateTime end) {
        // 先锁原考试行，串行化同一考试的并发补考请求，避免建出多场补考；
        // 锁须是事务内第一条语句，后续普通读的快照在拿到锁之后才建立，能看到前一事务已提交的补考名单
        List<Long> locked = jdbc.queryForList("SELECT id FROM exam WHERE id=? FOR UPDATE", Long.class, examId);
        if (locked.isEmpty()) throw new BizException(ErrorCode.NOT_FOUND);
        Exam src = exam(examId);
        if (!"SCORE_PUBLISHED".equals(src.getStatus())) throw new BizException(ErrorCode.RETAKE_SCORE_NOT_PUBLISHED);
        if (!end.isAfter(start)) throw new DetailedBizException(ErrorCode.PARAM_INVALID, "结束时间必须晚于开始时间");
        // 补考时间校验：结束时间须在将来，开始时间不得早于原考试结束时间
        if (!end.isAfter(LocalDateTime.now())) throw new DetailedBizException(ErrorCode.PARAM_INVALID, "补考结束时间必须晚于当前时间");
        if (src.getEndTime() != null && start.isBefore(src.getEndTime()))
            throw new DetailedBizException(ErrorCode.PARAM_INVALID, "补考开始时间不得早于原考试结束时间");
        List<Map<String, Object>> list = candidates(examId);
        if (list.isEmpty()) throw new BizException(ErrorCode.RETAKE_NO_CANDIDATE);
        Exam e = new Exam();
        e.setTitle(title); e.setPaperId(src.getPaperId()); e.setPlanId(src.getPlanId());
        e.setStartTime(start); e.setEndTime(end); e.setStatus("PUBLISHED");
        e.setPassScore(src.getPassScore()); e.setMaxSwitch(src.getMaxSwitch() == null ? 3 : src.getMaxSwitch());
        e.setParentExamId(examId); e.setCreateBy(teacherId);
        examMapper.insert(e);
        list.forEach(c -> candidateMapper.insert(e.getId(), ((Number) c.get("userId")).longValue(), "MAKEUP"));
        return Map.of("id", e.getId(), "candidates", list.size());
    }

    private List<Map<String, Object>> candidates(long examId) {
        String sql = "SELECT u.id user_id, u.real_name, COALESCE(d.dept_name, '') dept_name, r.status, r.total_score, r.passed "
                + "FROM (SELECT user_id FROM exam_candidate WHERE exam_id = ? UNION SELECT user_id FROM exam_record WHERE exam_id = ?) s "
                + "JOIN sys_user u ON u.id = s.user_id LEFT JOIN sys_dept d ON d.id = u.dept_id "
                + "LEFT JOIN exam_record r ON r.exam_id = ? AND r.user_id = u.id "
                + "WHERE NOT EXISTS (SELECT 1 FROM exam_candidate c JOIN exam k ON k.id = c.exam_id WHERE k.parent_exam_id = ? AND c.user_id = u.id) "
                + "ORDER BY u.dept_id, u.id";
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList(sql, examId, examId, examId, examId)) {
            if (flag(r.get("passed")) == 1) continue;                     // 已及格
            boolean scored = r.get("total_score") != null && "GRADED".equals(r.get("status"));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("userId", r.get("user_id")); m.put("name", r.get("real_name")); m.put("dept", r.get("dept_name"));
            m.put("totalScore", r.get("total_score"));
            m.put("reason", scored ? "FAIL" : "ABSENT");
            m.put("recordStatus", r.get("status") == null ? "NOT_STARTED" : r.get("status"));
            out.add(m);
        }
        return out;
    }

    private Exam exam(long id) {
        Exam e = examMapper.selectById(id);
        if (e == null) throw new BizException(ErrorCode.NOT_FOUND);
        return e;
    }
    private static int flag(Object o) {
        if (o instanceof Boolean b) return b ? 1 : 0;
        return o == null ? 0 : ((Number) o).intValue();
    }
}

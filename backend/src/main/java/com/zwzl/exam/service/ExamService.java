package com.zwzl.exam.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zwzl.common.BizException;
import com.zwzl.common.ErrorCode;
import com.zwzl.common.entity.SysUserLite;
import com.zwzl.common.mapper.SysUserLiteMapper;
import com.zwzl.exam.entity.AnswerDetail;
import com.zwzl.exam.entity.Exam;
import com.zwzl.exam.entity.ExamRecord;
import com.zwzl.exam.mapper.AnswerDetailMapper;
import com.zwzl.exam.mapper.ExamCandidateMapper;
import com.zwzl.exam.mapper.ExamMapper;
import com.zwzl.exam.mapper.ExamRecordMapper;
import com.zwzl.question.entity.Paper;
import com.zwzl.question.entity.Question;
import com.zwzl.question.mapper.PaperMapper;
import com.zwzl.question.mapper.PaperQuestionMapper;
import com.zwzl.question.mapper.QuestionMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** 在线考试与阅卷（M7） */
@Service
public class ExamService {
    private static final DateTimeFormatter TS = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private final ExamMapper examMapper;
    private final ExamRecordMapper recordMapper;
    private final AnswerDetailMapper detailMapper;
    private final ExamCandidateMapper candidateMapper;
    private final PaperMapper paperMapper;
    private final PaperQuestionMapper pqMapper;
    private final QuestionMapper qMapper;
    private final SysUserLiteMapper userMapper;
    private final SubjectiveGrader grader;
    private final ObjectMapper om;
    private final Map<Long, Object> submitLocks = new ConcurrentHashMap<>();   // 对应 exam:submit:lock:{recordId}

    public ExamService(ExamMapper examMapper, ExamRecordMapper recordMapper, AnswerDetailMapper detailMapper, ExamCandidateMapper candidateMapper,
                       PaperMapper paperMapper, PaperQuestionMapper pqMapper, QuestionMapper qMapper, SysUserLiteMapper userMapper,
                       SubjectiveGrader grader, ObjectMapper om) {
        this.examMapper = examMapper; this.recordMapper = recordMapper; this.detailMapper = detailMapper; this.candidateMapper = candidateMapper;
        this.paperMapper = paperMapper; this.pqMapper = pqMapper; this.qMapper = qMapper; this.userMapper = userMapper; this.grader = grader; this.om = om;
    }

    // ---------- 教员：发布考试 ----------
    @Transactional
    public Map<String, Object> publish(long teacherId, String title, long paperId, Long planId, LocalDateTime start, LocalDateTime end,
                                       BigDecimal passScore, int maxSwitch, List<Long> userIds) {
        Paper p = paperMapper.selectById(paperId);
        if (p == null || !end.isAfter(start)) throw new BizException(ErrorCode.PARAM_INVALID);
        p.setStatus("LOCKED"); paperMapper.updateById(p);
        Exam e = new Exam();
        e.setTitle(title); e.setPaperId(paperId); e.setPlanId(planId); e.setStartTime(start); e.setEndTime(end);
        e.setStatus("PUBLISHED"); e.setPassScore(passScore == null ? p.getPassScore() : passScore); e.setMaxSwitch(maxSwitch); e.setCreateBy(teacherId);
        examMapper.insert(e);
        userIds.forEach(u -> candidateMapper.insert(e.getId(), u, "ENROLL"));
        return Map.of("id", e.getId());
    }

    public List<Map<String, Object>> exams(long userId, boolean student) {
        List<Exam> list = student ? candidateMapper.exams(userId).stream().map(examMapper::selectById).filter(Objects::nonNull).toList()
                : examMapper.selectList(Wrappers.<Exam>lambdaQuery().orderByDesc(Exam::getId));
        return list.stream().map(e -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", e.getId()); m.put("title", e.getTitle()); m.put("paperId", e.getPaperId());
            m.put("startTime", e.getStartTime().format(TS)); m.put("endTime", e.getEndTime().format(TS)); m.put("status", e.getStatus());
            m.put("passScore", e.getPassScore()); m.put("maxSwitch", e.getMaxSwitch());
            m.put("parentExamId", e.getParentExamId());                       // 补考指向原考试
            m.put("durationMin", paperMapper.selectById(e.getPaperId()).getDurationMin());
            m.put("candidates", candidateMapper.users(e.getId()).size());
            if (student) {
                ExamRecord r = recordOf(e.getId(), userId);
                m.put("recordId", r == null ? null : r.getId()); m.put("recordStatus", r == null ? "NOT_STARTED" : r.getStatus());
                m.put("score", r != null && r.getPublished() == 1 ? r.getTotalScore() : null);
            }
            return m;
        }).toList();
    }

    // ---------- 学员：开考 ----------
    @Transactional
    public Map<String, Object> start(long userId, long examId) {
        Exam e = examMapper.selectById(examId);
        if (e == null) throw new BizException(ErrorCode.NOT_FOUND);
        LocalDateTime now = LocalDateTime.now();
        if (now.isBefore(e.getStartTime()) || now.isAfter(e.getEndTime())) throw new BizException(ErrorCode.EXAM_NOT_IN_WINDOW);
        if (candidateMapper.exists(examId, userId) == 0) throw new BizException(ErrorCode.EXAM_NOT_CANDIDATE);
        ExamRecord r = recordOf(examId, userId);
        if (r != null && !"ANSWERING".equals(r.getStatus()) && !"NOT_STARTED".equals(r.getStatus())) throw new BizException(ErrorCode.EXAM_ALREADY_SUBMITTED);
        if (r == null) {
            Paper p = paperMapper.selectById(e.getPaperId());
            r = new ExamRecord();
            r.setExamId(examId); r.setUserId(userId); r.setStatus("ANSWERING"); r.setStartAt(now);
            LocalDateTime dl = now.plusMinutes(p.getDurationMin());
            r.setDeadlineAt(dl.isAfter(e.getEndTime()) ? e.getEndTime() : dl); r.setSwitchCount(0); r.setPublished(0);
            recordMapper.insert(r);
            List<Map<String, Object>> pqs = new ArrayList<>(pqMapper.list(e.getPaperId()));
            Collections.shuffle(pqs);                                            // 题序乱序并固化
            for (int i = 0; i < pqs.size(); i++) {
                Long qid = ((Number) pqs.get(i).get("questionId")).longValue();
                Question q = qMapper.selectById(qid);
                AnswerDetail d = new AnswerDetail();
                d.setRecordId(r.getId()); d.setQuestionId(qid); d.setSortNo(i + 1); d.setOptionOrder(shuffleKeys(q.getOptions()));
                detailMapper.insert(d);
            }
        }
        return paperView(r, false);
    }

    /** 答题视图：不含答案；选项按固化的乱序顺序返回，答案仍用原选项字母 */
    public Map<String, Object> paperView(ExamRecord r, boolean withScore) {
        Exam e = examMapper.selectById(r.getExamId());
        Map<Long, BigDecimal> scores = new HashMap<>();
        pqMapper.list(e.getPaperId()).forEach(m -> scores.put(((Number) m.get("questionId")).longValue(), (BigDecimal) m.get("score")));
        List<Map<String, Object>> qs = details(r.getId()).stream().map(d -> {
            Question q = qMapper.selectById(d.getQuestionId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("detailId", d.getId()); m.put("questionId", q.getId()); m.put("sortNo", d.getSortNo()); m.put("qType", q.getQType());
            m.put("stem", q.getStem()); m.put("score", scores.get(q.getId())); m.put("options", orderedOptions(q.getOptions(), d.getOptionOrder()));
            m.put("answer", d.getUserAnswer());
            if (withScore) {
                m.put("correctAnswer", q.getAnswer()); m.put("autoScore", d.getAutoScore()); m.put("aiScore", d.getAiScore());
                m.put("aiComment", d.getAiComment()); m.put("finalScore", d.getFinalScore()); m.put("gradeStatus", d.getGradeStatus());
                m.put("scoreSource", d.getScoreSource()); m.put("scorePoints", q.getScorePoints());
            }
            return m;
        }).toList();
        Map<String, Object> v = new LinkedHashMap<>();
        v.put("recordId", r.getId()); v.put("examId", e.getId()); v.put("title", e.getTitle()); v.put("status", r.getStatus());
        v.put("deadlineAt", r.getDeadlineAt() == null ? null : r.getDeadlineAt().format(TS));
        v.put("serverTime", LocalDateTime.now().format(TS)); v.put("switchCount", r.getSwitchCount()); v.put("maxSwitch", e.getMaxSwitch());
        v.put("totalScore", r.getTotalScore()); v.put("objectiveScore", r.getObjectiveScore()); v.put("subjectiveScore", r.getSubjectiveScore());
        v.put("passed", r.getPassed()); v.put("submitType", r.getSubmitType());
        SysUserLite u = userMapper.selectById(r.getUserId());
        v.put("student", u == null ? "" : u.getRealName());
        v.put("questions", qs);
        return v;
    }

    public Map<String, Object> view(long userId, long recordId, boolean teacher) {
        ExamRecord r = record(recordId);
        if (!teacher && r.getUserId() != userId) throw new BizException(ErrorCode.FORBIDDEN);
        boolean showScore = teacher || r.getPublished() == 1;
        return paperView(r, showScore);
    }

    // ---------- 学员：暂存、切屏、交卷 ----------
    public void saveAnswer(long userId, long recordId, long questionId, String answer) {
        ExamRecord r = own(userId, recordId);
        if (!"ANSWERING".equals(r.getStatus())) throw new BizException(ErrorCode.EXAM_ALREADY_SUBMITTED);
        if (LocalDateTime.now().isAfter(r.getDeadlineAt())) { submit(userId, recordId, "AUTO"); throw new BizException(ErrorCode.EXAM_ALREADY_SUBMITTED); }
        AnswerDetail d = detailMapper.selectOne(Wrappers.<AnswerDetail>lambdaQuery().eq(AnswerDetail::getRecordId, recordId).eq(AnswerDetail::getQuestionId, questionId));
        if (d == null) throw new BizException(ErrorCode.NOT_FOUND);
        d.setUserAnswer(answer == null ? null : answer.length() > 2000 ? answer.substring(0, 2000) : answer);
        detailMapper.updateById(d);
    }

    public Map<String, Object> switchScreen(long userId, long recordId) {
        ExamRecord r = own(userId, recordId);
        if (!"ANSWERING".equals(r.getStatus())) return Map.of("switchCount", r.getSwitchCount(), "forced", false);
        r.setSwitchCount(r.getSwitchCount() + 1); recordMapper.updateById(r);
        int max = examMapper.selectById(r.getExamId()).getMaxSwitch();
        boolean force = r.getSwitchCount() > max;
        if (force) submit(userId, recordId, "FORCE");
        return Map.of("switchCount", r.getSwitchCount(), "maxSwitch", max, "forced", force);
    }

    /** 交卷（幂等）：同一答卷只判分一次 */
    public Map<String, Object> submit(long userId, long recordId, String type) {
        Object lock = submitLocks.computeIfAbsent(recordId, k -> new Object());
        synchronized (lock) {
            ExamRecord r = own(userId, recordId);
            if (!"ANSWERING".equals(r.getStatus())) return Map.of("status", r.getStatus(), "duplicate", true);
            r.setStatus("SUBMITTED"); r.setSubmitAt(LocalDateTime.now()); r.setSubmitType(type);
            recordMapper.updateById(r);
            grade(r);
            return Map.of("status", r.getStatus(), "objectiveScore", r.getObjectiveScore(), "duplicate", false);
        }
    }

    /** 每 30 秒扫描到时未交卷的答卷，自动交卷（对应 exam:deadline 队列，V1.0 以数据库扫描实现） */
    @Scheduled(fixedDelay = 30_000)
    public void autoSubmit() {
        for (ExamRecord r : recordMapper.selectList(Wrappers.<ExamRecord>lambdaQuery().eq(ExamRecord::getStatus, "ANSWERING").lt(ExamRecord::getDeadlineAt, LocalDateTime.now())))
            submit(r.getUserId(), r.getId(), "AUTO");
    }

    private void grade(ExamRecord r) {
        Exam e = examMapper.selectById(r.getExamId());
        Map<Long, BigDecimal> scores = new HashMap<>();
        pqMapper.list(e.getPaperId()).forEach(m -> scores.put(((Number) m.get("questionId")).longValue(), (BigDecimal) m.get("score")));
        double obj = 0, sub = 0; boolean pending = false;
        for (AnswerDetail d : details(r.getId())) {
            Question q = qMapper.selectById(d.getQuestionId());
            double full = scores.get(q.getId()).doubleValue();
            if ("SHORT".equals(q.getQType())) {
                var res = grader.grade(q.getStem(), q.getScorePoints(), d.getUserAnswer(), r.getUserId());
                d.setAiScore(BigDecimal.valueOf(Math.round(Math.min(full, res.score() * full / totalPoints(q.getScorePoints())) * 10) / 10.0));
                d.setAiComment(json(res.points())); d.setGradeStatus("PENDING_MANUAL"); d.setScoreSource(res.source());
                sub += d.getAiScore().doubleValue(); pending = true;
            } else {
                boolean ok = normalize(d.getUserAnswer()).equals(normalize(q.getAnswer()));
                d.setIsCorrect(ok ? 1 : 0); d.setAutoScore(BigDecimal.valueOf(ok ? full : 0)); d.setFinalScore(d.getAutoScore());
                d.setGradeStatus("AUTO_DONE"); d.setScoreSource("AUTO");
                obj += ok ? full : 0;
            }
            detailMapper.updateById(d);
        }
        r.setObjectiveScore(BigDecimal.valueOf(obj)); r.setSubjectiveScore(BigDecimal.valueOf(Math.round(sub * 10) / 10.0));
        r.setStatus(pending ? "REVIEWING" : "GRADED");
        if (!pending) finishScore(r, e);
        recordMapper.updateById(r);
    }

    // ---------- 教员：复核与发布 ----------
    public List<Map<String, Object>> records(long examId) {
        return recordMapper.selectList(Wrappers.<ExamRecord>lambdaQuery().eq(ExamRecord::getExamId, examId).orderByAsc(ExamRecord::getId)).stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            SysUserLite u = userMapper.selectById(r.getUserId());
            m.put("recordId", r.getId()); m.put("student", u.getRealName()); m.put("status", r.getStatus()); m.put("submitType", r.getSubmitType());
            m.put("switchCount", r.getSwitchCount()); m.put("objectiveScore", r.getObjectiveScore()); m.put("subjectiveScore", r.getSubjectiveScore());
            m.put("totalScore", r.getTotalScore()); m.put("passed", r.getPassed()); m.put("published", r.getPublished());
            return m;
        }).toList();
    }

    @Transactional
    public Map<String, Object> reviewDetail(long teacherId, long detailId, double score) {
        AnswerDetail d = detailMapper.selectById(detailId);
        if (d == null) throw new BizException(ErrorCode.NOT_FOUND);
        ExamRecord r = record(d.getRecordId());
        Exam e = examMapper.selectById(r.getExamId());
        double full = pqMapper.list(e.getPaperId()).stream().filter(m -> ((Number) m.get("questionId")).longValue() == d.getQuestionId())
                .map(m -> ((BigDecimal) m.get("score")).doubleValue()).findFirst().orElse(0.0);
        if (score < 0 || score > full) throw new BizException(ErrorCode.PARAM_INVALID);
        d.setFinalScore(BigDecimal.valueOf(score)); d.setReviewerId(teacherId); d.setGradeStatus("CONFIRMED");
        if (d.getAiScore() != null && d.getAiScore().doubleValue() == score && "AI".equals(d.getScoreSource())) d.setScoreSource("AI_CONFIRMED");
        else if (d.getAiScore() == null || d.getAiScore().doubleValue() != score) d.setScoreSource("MANUAL");
        detailMapper.updateById(d);
        boolean allDone = details(r.getId()).stream().allMatch(x -> !"PENDING_MANUAL".equals(x.getGradeStatus()));
        if (allDone) {
            r.setSubjectiveScore(BigDecimal.valueOf(details(r.getId()).stream().filter(x -> x.getAiScore() != null || "MANUAL".equals(x.getScoreSource()))
                    .filter(x -> x.getAutoScore() == null).mapToDouble(x -> x.getFinalScore().doubleValue()).sum()));
            r.setStatus("GRADED"); finishScore(r, e); recordMapper.updateById(r);
        }
        return Map.of("detailId", detailId, "finalScore", score, "recordStatus", r.getStatus());
    }

    @Transactional
    public Map<String, Object> publishScores(long examId) {
        List<ExamRecord> rs = recordMapper.selectList(Wrappers.<ExamRecord>lambdaQuery().eq(ExamRecord::getExamId, examId));
        if (rs.stream().anyMatch(r -> "REVIEWING".equals(r.getStatus()))) throw new BizException(ErrorCode.EXAM_REVIEW_PENDING);
        rs.stream().filter(r -> "GRADED".equals(r.getStatus())).forEach(r -> { r.setPublished(1); recordMapper.updateById(r); });
        Exam e = examMapper.selectById(examId); e.setStatus("SCORE_PUBLISHED"); examMapper.updateById(e);
        return Map.of("published", rs.stream().filter(r -> "GRADED".equals(r.getStatus())).count());
    }

    private void finishScore(ExamRecord r, Exam e) {
        double total = r.getObjectiveScore().doubleValue() + (r.getSubjectiveScore() == null ? 0 : r.getSubjectiveScore().doubleValue());
        r.setTotalScore(BigDecimal.valueOf(total)); r.setPassed(total >= e.getPassScore().doubleValue() ? 1 : 0);
    }

    // ---------- 工具 ----------
    private ExamRecord recordOf(long examId, long userId) {
        return recordMapper.selectOne(Wrappers.<ExamRecord>lambdaQuery().eq(ExamRecord::getExamId, examId).eq(ExamRecord::getUserId, userId));
    }
    private ExamRecord record(long id) { ExamRecord r = recordMapper.selectById(id); if (r == null) throw new BizException(ErrorCode.NOT_FOUND); return r; }
    private ExamRecord own(long userId, long id) { ExamRecord r = record(id); if (r.getUserId() != userId) throw new BizException(ErrorCode.FORBIDDEN); return r; }
    private List<AnswerDetail> details(long recordId) {
        return detailMapper.selectList(Wrappers.<AnswerDetail>lambdaQuery().eq(AnswerDetail::getRecordId, recordId).orderByAsc(AnswerDetail::getSortNo));
    }
    private String shuffleKeys(String options) {
        if (options == null) return null;
        try { List<String> keys = new ArrayList<>(); om.readTree(options).forEach(o -> keys.add(o.path("key").asText())); Collections.shuffle(keys); return String.join(",", keys); }
        catch (Exception ex) { return null; }
    }
    private List<Map<String, String>> orderedOptions(String options, String order) {
        if (options == null) return List.of();
        try {
            Map<String, String> byKey = new LinkedHashMap<>();
            for (JsonNode o : om.readTree(options)) byKey.put(o.path("key").asText(), o.path("text").asText());
            List<String> keys = order == null ? new ArrayList<>(byKey.keySet()) : List.of(order.split(","));
            return keys.stream().map(k -> Map.of("key", k, "text", byKey.get(k))).toList();
        } catch (Exception ex) { return List.of(); }
    }
    private double totalPoints(String sp) {
        try { double t = 0; for (JsonNode p : om.readTree(sp)) t += p.path("score").asDouble(); return t == 0 ? 1 : t; } catch (Exception ex) { return 1; }
    }
    private static String normalize(String a) {
        if (a == null) return "";
        String[] parts = a.replace(" ", "").toUpperCase().split(",");
        Arrays.sort(parts);
        return String.join(",", parts);
    }
    private String json(Object o) { try { return om.writeValueAsString(o); } catch (Exception e) { return null; } }
}

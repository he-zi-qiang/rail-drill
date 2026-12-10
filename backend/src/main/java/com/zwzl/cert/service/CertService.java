package com.zwzl.cert.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.zwzl.cert.CertificateEvaluator;
import com.zwzl.cert.entity.*;
import com.zwzl.cert.mapper.*;
import com.zwzl.common.BizException;
import com.zwzl.common.CurrentUser;
import com.zwzl.common.DeptScope;
import com.zwzl.common.ErrorCode;
import com.zwzl.common.entity.*;
import com.zwzl.common.mapper.*;
import com.zwzl.drill.entity.DrillRecord;
import com.zwzl.drill.entity.DrillScript;
import com.zwzl.drill.mapper.DrillRecordMapper;
import com.zwzl.drill.mapper.DrillScriptMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** 培训计划、报名审批、资格评定与证书（何梓强，M2） */
@Service
public class CertService {
    private static final Logger log = LoggerFactory.getLogger(CertService.class);
    private static final int CERT_NO_RETRY = 5;
    private static final DateTimeFormatter D = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter DT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final TrainingPlanMapper planMapper;
    private final TrainingEnrollMapper enrollMapper;
    private final PlanDrillScriptMapper planScriptMapper;
    private final CertificateMapper certMapper;
    private final ExamScoreMapper examScoreMapper;
    private final DrillRecordMapper drillMapper;
    private final DrillScriptMapper scriptMapper;
    private final SysUserLiteMapper userMapper;
    private final SysDeptLiteMapper deptMapper;
    private final SysPostLiteMapper postMapper;
    private final SysMessageMapper messageMapper;
    private final CertificateEvaluator evaluator;
    private final DeptScope scope;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;

    public CertService(TrainingPlanMapper planMapper, TrainingEnrollMapper enrollMapper, PlanDrillScriptMapper planScriptMapper,
                       CertificateMapper certMapper, ExamScoreMapper examScoreMapper, DrillRecordMapper drillMapper,
                       DrillScriptMapper scriptMapper, SysUserLiteMapper userMapper, SysDeptLiteMapper deptMapper,
                       SysPostLiteMapper postMapper, SysMessageMapper messageMapper, CertificateEvaluator evaluator,
                       DeptScope scope, JdbcTemplate jdbc, PlatformTransactionManager txManager) {
        this.scope = scope; this.jdbc = jdbc; this.tx = new TransactionTemplate(txManager);
        this.planMapper = planMapper; this.enrollMapper = enrollMapper; this.planScriptMapper = planScriptMapper;
        this.certMapper = certMapper; this.examScoreMapper = examScoreMapper; this.drillMapper = drillMapper;
        this.scriptMapper = scriptMapper; this.userMapper = userMapper; this.deptMapper = deptMapper;
        this.postMapper = postMapper; this.messageMapper = messageMapper; this.evaluator = evaluator;
    }

    public List<Map<String, Object>> plans() {
        return planMapper.selectList(Wrappers.<TrainingPlan>lambdaQuery().orderByAsc(TrainingPlan::getId)).stream().map(p -> {
            List<PlanDrillScript> ps = planScriptMapper.selectList(Wrappers.<PlanDrillScript>lambdaQuery().eq(PlanDrillScript::getPlanId, p.getId()));
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(p.getId())); m.put("name", p.getTitle()); m.put("postId", p.getPostId());
            m.put("enrollStart", p.getEnrollStart().format(D)); m.put("enrollEnd", p.getEnrollEnd().format(D));
            m.put("assessScript", scriptName(ps, "ASSESS")); m.put("practiceScript", scriptName(ps, "PRACTICE"));
            m.put("status", p.getStatus());
            m.put("approved", countEnroll(p.getId(), "APPROVED")); m.put("pending", countEnroll(p.getId(), "PENDING"));
            return m;
        }).toList();
    }

    /** 报名列表：主管只看本部门及下级部门 */
    public List<Map<String, Object>> enrolls() {
        Set<Long> depts = scope.visible(CurrentUser.get());
        return enrollRows(enrollMapper.selectList(Wrappers.<TrainingEnroll>lambdaQuery().orderByDesc(TrainingEnroll::getId)).stream()
                .filter(e -> DeptScope.covers(depts, userMapper.selectById(e.getUserId()).getDeptId())).toList());
    }

    private List<Map<String, Object>> enrollRows(List<TrainingEnroll> list) {
        return list.stream().map(e -> {
            SysUserLite u = userMapper.selectById(e.getUserId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(e.getId())); m.put("userId", String.valueOf(e.getUserId())); m.put("name", u.getRealName());
            m.put("dept", deptName(u.getDeptId())); m.put("postId", u.getPostId()); m.put("planId", String.valueOf(e.getPlanId()));
            m.put("planName", planMapper.selectById(e.getPlanId()).getTitle());
            m.put("applyTime", e.getCreateTime() == null ? "" : e.getCreateTime().format(DT)); m.put("status", e.getStatus());
            m.put("approver", e.getApproverId() == null ? "" : userMapper.selectById(e.getApproverId()).getRealName());
            m.put("remark", e.getRejectReason());
            return m;
        }).toList();
    }

    @Transactional
    public Map<String, Object> audit(long approverId, long enrollId, String status, String rejectReason) {
        TrainingEnroll e = enrollMapper.selectById(enrollId);
        if (e == null) throw new BizException(ErrorCode.NOT_FOUND);
        if (!"PENDING".equals(e.getStatus())) throw new BizException(ErrorCode.ENROLL_STATUS_INVALID);
        if ("REJECTED".equals(status) && (rejectReason == null || rejectReason.isBlank())) throw new BizException(ErrorCode.PARAM_INVALID);
        e.setStatus(status); e.setApproverId(approverId); e.setRejectReason(rejectReason);
        enrollMapper.updateById(e);
        notify(e.getUserId(), "ENROLL", e.getId(), "报名审批结果", "APPROVED".equals(status) ? "你的培训报名已通过。" : "你的培训报名被驳回：" + rejectReason);
        return Map.of("id", enrollId, "status", status);
    }

    /** 新建培训计划：须绑定 1 个已发布的考核剧本；报名开始时间已到则直接进入报名中 */
    @Transactional
    public Map<String, Object> createPlan(long userId, String title, long postId, LocalDateTime start, LocalDateTime end, long assessScriptId, Long practiceScriptId) {
        if (!end.isAfter(start)) throw new BizException(ErrorCode.PARAM_INVALID);
        DrillScript s = scriptMapper.selectById(assessScriptId);
        if (s == null || !"PUBLISHED".equals(s.getStatus())) throw new BizException(ErrorCode.DRILL_SCRIPT_NOT_PUBLISHED);
        TrainingPlan p = new TrainingPlan();
        p.setTitle(title); p.setPostId(postId); p.setEnrollStart(start); p.setEnrollEnd(end); p.setCreateBy(userId);
        p.setStatus(LocalDateTime.now().isBefore(start) ? "DRAFT" : "ENROLLING");
        planMapper.insert(p);
        PlanDrillScript a = new PlanDrillScript(); a.setPlanId(p.getId()); a.setScriptId(assessScriptId); a.setPurpose("ASSESS"); planScriptMapper.insert(a);
        if (practiceScriptId != null && practiceScriptId != assessScriptId) {
            PlanDrillScript pr = new PlanDrillScript(); pr.setPlanId(p.getId()); pr.setScriptId(practiceScriptId); pr.setPurpose("PRACTICE"); planScriptMapper.insert(pr);
        }
        return Map.of("id", p.getId(), "status", p.getStatus());
    }

    /** 计划状态推进：DRAFT → ENROLLING → IN_PROGRESS → FINISHED */
    @Transactional
    public Map<String, Object> advancePlan(long planId) {
        TrainingPlan p = planMapper.selectById(planId);
        if (p == null) throw new BizException(ErrorCode.NOT_FOUND);
        String next = Map.of("DRAFT", "ENROLLING", "ENROLLING", "IN_PROGRESS", "IN_PROGRESS", "FINISHED").get(p.getStatus());
        if (next == null) throw new BizException(ErrorCode.DRILL_STATUS_INVALID);
        p.setStatus(next); planMapper.updateById(p);
        return Map.of("id", planId, "status", next);
    }

    /** 学员报名：计划须在报名中且在报名时间内、面向学员岗位，不能重复报名（取消后可再报） */
    @Transactional
    public Map<String, Object> enroll(long userId, long planId) {
        TrainingPlan p = planMapper.selectById(planId);
        if (p == null) throw new BizException(ErrorCode.NOT_FOUND);
        LocalDateTime now = LocalDateTime.now();
        if (!"ENROLLING".equals(p.getStatus()) || now.isBefore(p.getEnrollStart()) || now.isAfter(p.getEnrollEnd())) throw new BizException(ErrorCode.ENROLL_NOT_OPEN);
        SysUserLite u = userMapper.selectById(userId);
        if (!Objects.equals(u.getPostId(), p.getPostId())) throw new BizException(ErrorCode.ENROLL_POST_MISMATCH);
        TrainingEnroll e = enrollMapper.selectOne(Wrappers.<TrainingEnroll>lambdaQuery().eq(TrainingEnroll::getPlanId, planId).eq(TrainingEnroll::getUserId, userId));
        if (e != null && !"CANCELLED".equals(e.getStatus()) && !"REJECTED".equals(e.getStatus())) throw new BizException(ErrorCode.ENROLL_EXISTS);
        if (e == null) { e = new TrainingEnroll(); e.setPlanId(planId); e.setUserId(userId); }
        e.setStatus("PENDING"); e.setApproverId(null); e.setRejectReason(null); e.setCreateTime(now);
        if (e.getId() == null) enrollMapper.insert(e); else enrollMapper.updateById(e);
        return Map.of("id", e.getId(), "status", "PENDING");
    }

    public List<Map<String, Object>> myEnrolls(long userId) {
        return enrollRows(enrollMapper.selectList(Wrappers.<TrainingEnroll>lambdaQuery().eq(TrainingEnroll::getUserId, userId).orderByDesc(TrainingEnroll::getId)));
    }

    @Transactional
    public Map<String, Object> cancel(long userId, long enrollId) {
        TrainingEnroll e = enrollMapper.selectById(enrollId);
        if (e == null || e.getUserId() != userId) throw new BizException(ErrorCode.NOT_FOUND);
        if (!List.of("PENDING", "APPROVED").contains(e.getStatus())) throw new BizException(ErrorCode.ENROLL_STATUS_INVALID);
        e.setStatus("CANCELLED"); enrollMapper.updateById(e);
        return Map.of("id", enrollId, "status", "CANCELLED");
    }

    /**
     * 资格评定：计划须进行中或已结束；理论及格 且 考核演练已确认、AI 评分已完成、最高分不低于岗位演练及格线。
     * 逐人一个事务，单人失败不影响他人；证书编号冲突时重新取号。
     */
    public List<Map<String, Object>> evaluate(long planId, List<Long> userIds) {
        TrainingPlan plan = planMapper.selectById(planId);
        if (plan == null) throw new BizException(ErrorCode.NOT_FOUND);
        if (!List.of("IN_PROGRESS", "FINISHED").contains(plan.getStatus())) throw new BizException(ErrorCode.DRILL_STATUS_INVALID);
        SysPostLite post = postMapper.selectById(plan.getPostId());
        return userIds.stream().distinct().map(uid -> evaluateOne(plan, post, uid)).toList();
    }

    private Map<String, Object> evaluateOne(TrainingPlan plan, SysPostLite post, Long uid) {
        SysUserLite u = userMapper.selectById(uid);
        if (u == null) return refuse(uid, "", "学员不存在");
        for (int i = 0; i < CERT_NO_RETRY; i++) {
            try { return tx.execute(st -> doEvaluate(plan, post, u)); }
            catch (DuplicateKeyException e) { log.warn("证书编号冲突，重新取号：userId={}", uid); }
            catch (RuntimeException e) { log.error("资格评定失败：userId={}", uid, e); break; }
        }
        return refuse(uid, u.getRealName(), "评定失败，请稍后重试");
    }

    private Map<String, Object> doEvaluate(TrainingPlan plan, SysPostLite post, SysUserLite u) {
        Long uid = u.getId();
        // 先锁报名行：同一学员的并发评定排队执行，后来者能看到前者发的证
        TrainingEnroll en = enrollMapper.selectOne(Wrappers.<TrainingEnroll>lambdaQuery().eq(TrainingEnroll::getPlanId, plan.getId())
                .eq(TrainingEnroll::getUserId, uid).last("FOR UPDATE"));
        if (en == null || !"APPROVED".equals(en.getStatus())) return refuse(uid, u.getRealName(), ErrorCode.DRILL_NOT_ENROLLED.msg());
        // 同岗位有效证书，或本计划已发过未吊销的证书，不再发；其他计划的证书即将到期时允许复训换证
        boolean hasValid = certMapper.selectCount(Wrappers.<Certificate>lambdaQuery().eq(Certificate::getUserId, uid).eq(Certificate::getPostId, plan.getPostId())
                .and(w -> w.eq(Certificate::getStatus, "VALID").or(x -> x.eq(Certificate::getPlanId, plan.getId()).ne(Certificate::getStatus, "REVOKED")))) > 0;
        if (hasValid) return refuse(uid, u.getRealName(), ErrorCode.CERT_ALREADY_VALID.msg());
        Map<String, Object> exam = examScoreMapper.bestRecord(plan.getId(), uid);
        boolean examPassed = exam != null && toInt(exam.get("passed")) == 1;
        Optional<DrillRecord> best = drillMapper.selectList(Wrappers.<DrillRecord>lambdaQuery().eq(DrillRecord::getUserId, uid)
                        .eq(DrillRecord::getPlanId, plan.getId()).eq(DrillRecord::getPurpose, "ASSESS").isNull(DrillRecord::getFallbackNodeSeq)).stream()
                .filter(d -> "CONFIRMED".equals(d.getStatus()) && List.of("DONE", "MANUAL").contains(d.getAiScoreStatus()) && d.getFinalScore() != null)
                .max(Comparator.comparing(DrillRecord::getFinalScore));
        var r = evaluator.evaluate(new CertificateEvaluator.Input(examPassed, best.isPresent(), best.isPresent(),
                best.map(d -> d.getFinalScore().doubleValue()).orElse(0.0), post.getDrillPassScore().doubleValue(),
                post.getCertValidMonths()), LocalDate.now());
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("userId", uid); row.put("name", u.getRealName());
        row.put("examScore", exam == null ? null : exam.get("score"));
        row.put("drillScore", best.map(DrillRecord::getFinalScore).orElse(null));
        row.put("issued", r.issued());
        if (!r.issued()) { row.put("reason", r.reason().msg()); return row; }
        Certificate c = new Certificate();
        c.setCertNo(nextCertNo(post.getPostCode())); c.setUserId(uid); c.setPostId(plan.getPostId());
        c.setPlanId(plan.getId()); c.setExamRecordId(((Number) exam.get("recordId")).longValue()); c.setDrillRecordId(best.get().getId());
        c.setIssueDate(r.issueDate()); c.setExpireDate(r.expireDate()); c.setStatus("VALID");
        certMapper.insert(c);
        notify(uid, "CERT", c.getId(), "资格证已发放", "证书编号 " + c.getCertNo() + "，有效期至 " + c.getExpireDate().format(D) + "。");
        row.put("certNo", c.getCertNo()); row.put("expireDate", c.getExpireDate().format(D));
        return row;
    }

    private static Map<String, Object> refuse(Long uid, String name, String reason) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("userId", uid); row.put("name", name); row.put("issued", false); row.put("reason", reason);
        return row;
    }

    /** 取该岗位当年最大流水号加 1（不能用张数加 1，编号有空缺时会与已有证书重复） */
    private String nextCertNo(String postCode) {
        int year = LocalDate.now().getYear();
        String prefix = postCode + "-" + year + "-";
        String max = jdbc.queryForObject("SELECT MAX(cert_no) FROM certificate WHERE LEFT(cert_no, ?) = ?", String.class, prefix.length(), prefix);
        return evaluator.certNo(postCode, year, max == null ? 1 : Long.parseLong(max.substring(prefix.length())) + 1);
    }

    public List<Map<String, Object>> certificates() {
        var me = CurrentUser.get();
        Set<Long> depts = scope.visible(me);
        return certMapper.selectList(Wrappers.<Certificate>lambdaQuery().orderByDesc(Certificate::getId)).stream()
                .filter(c -> c.getUserId() == me.id() || DeptScope.covers(depts, userMapper.selectById(c.getUserId()).getDeptId()))
        .map(c -> {
            SysUserLite u = userMapper.selectById(c.getUserId());
            Map<String, Object> exam = examScoreMapper.bestRecord(c.getPlanId(), c.getUserId());
            DrillRecord d = drillMapper.selectById(c.getDrillRecordId());
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(c.getId())); m.put("certNo", c.getCertNo()); m.put("userId", String.valueOf(c.getUserId()));
            m.put("name", u.getRealName()); m.put("dept", deptName(u.getDeptId())); m.put("postId", c.getPostId());
            m.put("planName", planMapper.selectById(c.getPlanId()).getTitle());
            // 只显示持证人本人的成绩（早期导入的证书没有对应的发证依据）
            boolean own = d != null && Objects.equals(d.getUserId(), c.getUserId());
            m.put("examScore", exam == null ? null : exam.get("score")); m.put("drillScore", own ? d.getFinalScore() : null);
            m.put("issueDate", c.getIssueDate().format(D)); m.put("expireDate", c.getExpireDate().format(D));
            m.put("status", c.getStatus()); m.put("revokeReason", c.getRevokeReason());
            return m;
        }).toList();
    }

    @Transactional
    public Map<String, Object> revoke(long certId, String reason) {
        Certificate c = certMapper.selectById(certId);
        if (c == null) throw new BizException(ErrorCode.NOT_FOUND);
        if (reason == null || reason.isBlank()) throw new BizException(ErrorCode.PARAM_INVALID);
        if ("REVOKED".equals(c.getStatus())) throw new BizException(ErrorCode.DRILL_STATUS_INVALID);
        c.setStatus("REVOKED"); c.setRevokeReason(reason); certMapper.updateById(c);
        notify(c.getUserId(), "CERT", certId, "资格证已吊销", reason);
        return Map.of("id", certId, "status", "REVOKED");
    }

    /** 每日 02:00 到期扫描：30 天内到期置 EXPIRING 并提醒，已过期置 EXPIRED */
    @Scheduled(cron = "0 0 2 * * *")
    public void scheduledScan() { scanExpiring(LocalDate.now()); }

    @Transactional
    public Map<String, Object> scanExpiring(LocalDate today) {
        int expiring = 0, expired = 0;
        for (Certificate c : certMapper.selectList(Wrappers.<Certificate>lambdaQuery().in(Certificate::getStatus, "VALID", "EXPIRING"))) {
            if (c.getExpireDate().isBefore(today)) {
                c.setStatus("EXPIRED"); certMapper.updateById(c); expired++;
            } else if ("VALID".equals(c.getStatus()) && !c.getExpireDate().isAfter(today.plusDays(30))) {
                c.setStatus("EXPIRING"); certMapper.updateById(c); expiring++;
                notify(c.getUserId(), "CERT", c.getId(), "资格证即将到期", "证书 " + c.getCertNo() + " 将于 " + c.getExpireDate().format(D) + " 到期，请报名复训。");
                SysUserLite u = userMapper.selectById(c.getUserId());
                leadersOf(u.getDeptId()).forEach(l -> notify(l, "CERT", c.getId(), "下属证书即将到期", u.getRealName() + " 的证书将于 " + c.getExpireDate().format(D) + " 到期。"));
            }
        }
        return Map.of("expiring", expiring, "expired", expired);
    }

    /** 学员所在部门中拥有“部门主管”角色的启用用户 */
    private List<Long> leadersOf(Long deptId) {
        return jdbc.queryForList("SELECT u.id FROM sys_user u JOIN sys_user_role ur ON ur.user_id = u.id JOIN sys_role r ON r.id = ur.role_id "
                + "WHERE r.role_code = 'DEPT_LEADER' AND u.status = 1 AND u.dept_id = ?", Long.class, deptId);
    }

    private void notify(Long receiver, String bizType, Long bizId, String title, String content) {
        SysMessage m = new SysMessage();
        m.setReceiverId(receiver); m.setBizType(bizType); m.setBizId(bizId); m.setTitle(title); m.setContent(content);
        m.setReadFlag(0); m.setCreateTime(LocalDateTime.now());
        messageMapper.insert(m);
    }

    private String scriptName(List<PlanDrillScript> ps, String purpose) {
        return ps.stream().filter(x -> purpose.equals(x.getPurpose())).findFirst().map(x -> {
            DrillScript s = scriptMapper.selectById(x.getScriptId()); return s.getTitle() + " v" + s.getVersion();
        }).orElse("");
    }

    private long countEnroll(Long planId, String status) {
        return enrollMapper.selectCount(Wrappers.<TrainingEnroll>lambdaQuery().eq(TrainingEnroll::getPlanId, planId).eq(TrainingEnroll::getStatus, status));
    }

    private String deptName(Long deptId) {
        if (deptId == null) return "";
        SysDeptLite d = deptMapper.selectById(deptId);
        return d == null ? "" : d.getDeptName();
    }

    private static int toInt(Object o) { return o == null ? 0 : ((Number) o).intValue(); }
}

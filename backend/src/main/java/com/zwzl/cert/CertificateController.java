package com.zwzl.cert;

import com.zwzl.cert.service.CertService;
import com.zwzl.common.CurrentUser;
import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;

/** 培训计划、报名审批、资格证接口（何梓强，M2），路径与《接口详细设计说明书》第 3 章一致 */
@RestController
@RequestMapping("/api")
public class CertificateController {
    private final CertService service;
    public CertificateController(CertService service) { this.service = service; }

    record AuditReq(@NotBlank @Pattern(regexp = "APPROVED|REJECTED") String status, String rejectReason) {}
    record EvaluateReq(@NotNull Long planId, @NotEmpty List<Long> userIds) {}
    record RevokeReq(@NotBlank String reason) {}

    record EnrollReq(@NotNull Long planId) {}
    record PlanReq(@NotBlank String title, @NotNull Long postId,
                   @NotNull @org.springframework.format.annotation.DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") java.time.LocalDateTime enrollStart,
                   @NotNull @org.springframework.format.annotation.DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") java.time.LocalDateTime enrollEnd,
                   @NotNull Long assessScriptId, Long practiceScriptId) {}

    @RequireRole({"TRAIN_ADMIN"})
    @PostMapping("/training-plans")
    public R<Map<String, Object>> createPlan(@Valid @RequestBody PlanReq r) {
        return R.ok(service.createPlan(CurrentUser.id(), r.title(), r.postId(), r.enrollStart(), r.enrollEnd(), r.assessScriptId(), r.practiceScriptId()));
    }

    @RequireRole({"TRAIN_ADMIN"})
    @PutMapping("/training-plans/{id}/advance")
    public R<Map<String, Object>> advance(@PathVariable long id) { return R.ok(service.advancePlan(id)); }

    @RequireRole({"STUDENT"})
    @PostMapping("/enrolls")
    public R<Map<String, Object>> enroll(@Valid @RequestBody EnrollReq req) { return R.ok(service.enroll(CurrentUser.id(), req.planId())); }

    @RequireRole({"STUDENT"})
    @GetMapping("/enrolls/mine")
    public R<List<Map<String, Object>>> mine() { return R.ok(service.myEnrolls(CurrentUser.id())); }

    @RequireRole({"STUDENT"})
    @PutMapping("/enrolls/{id}/cancel")
    public R<Map<String, Object>> cancel(@PathVariable long id) { return R.ok(service.cancel(CurrentUser.id(), id)); }

    @RequireRole({"TRAIN_ADMIN", "DEPT_LEADER", "ADMIN", "STUDENT"})
    @GetMapping("/training-plans")
    public R<List<Map<String, Object>>> plans() { return R.ok(service.plans()); }

    @RequireRole({"TRAIN_ADMIN", "DEPT_LEADER", "ADMIN"})
    @GetMapping("/enrolls")
    public R<List<Map<String, Object>>> enrolls() { return R.ok(service.enrolls()); }

    @RequireRole({"TRAIN_ADMIN"})
    @PutMapping("/enrolls/{id}/audit")
    public R<Map<String, Object>> audit(@PathVariable long id, @Valid @RequestBody AuditReq req) {
        return R.ok(service.audit(CurrentUser.id(), id, req.status(), req.rejectReason()));
    }

    @RequireRole({"TRAIN_ADMIN"})
    @PostMapping("/certificates/evaluate")
    public R<List<Map<String, Object>>> evaluate(@Valid @RequestBody EvaluateReq req) {
        return R.ok(service.evaluate(req.planId(), req.userIds()));
    }

    @RequireRole({"TRAIN_ADMIN", "DEPT_LEADER", "ADMIN", "STUDENT"})
    @GetMapping("/certificates")
    public R<List<Map<String, Object>>> certificates() { return R.ok(service.certificates()); }

    @RequireRole({"TRAIN_ADMIN"})
    @PutMapping("/certificates/{id}/revoke")
    public R<Map<String, Object>> revoke(@PathVariable long id, @Valid @RequestBody RevokeReq req) {
        return R.ok(service.revoke(id, req.reason()));
    }

    /** 手动触发到期扫描（演示与测试用；正式由每日 02:00 定时任务执行） */
    @RequireRole({"TRAIN_ADMIN", "ADMIN"})
    @PostMapping("/certificates/scan")
    public R<Map<String, Object>> scan() { return R.ok(service.scanExpiring(LocalDate.now())); }
}

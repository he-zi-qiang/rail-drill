package com.zwzl.exam;

import com.zwzl.common.CurrentUser;
import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import com.zwzl.exam.service.ExamService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/** 在线考试与阅卷（M7） */
@RestController
@RequestMapping("/api")
public class ExamController {
    private final ExamService service;
    public ExamController(ExamService service) { this.service = service; }

    record PublishReq(@NotBlank String title, @NotNull Long paperId, Long planId,
                      @NotNull @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
                      @NotNull @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime,
                      BigDecimal passScore, @Min(0) @Max(20) Integer maxSwitch, @NotEmpty List<Long> userIds) {}
    record AnswerReq(@NotNull Long questionId, String answer) {}
    record ReviewReq(@NotNull Double score) {}

    @GetMapping("/exams")
    public R<List<Map<String, Object>>> exams() {
        var u = CurrentUser.get();
        return R.ok(service.exams(u.id(), u.hasRole("STUDENT")));
    }

    @PostMapping("/exams")
    @RequireRole({"INSTRUCTOR"})
    public R<Map<String, Object>> publish(@Valid @RequestBody PublishReq r) {
        return R.ok(service.publish(CurrentUser.id(), r.title(), r.paperId(), r.planId(), r.startTime(), r.endTime(), r.passScore(),
                r.maxSwitch() == null ? 3 : r.maxSwitch(), r.userIds()));
    }

    @PostMapping("/exams/{id}/start")
    @RequireRole({"STUDENT"})
    public R<Map<String, Object>> start(@PathVariable long id) { return R.ok(service.start(CurrentUser.id(), id)); }

    @GetMapping("/exam-records/{id}")
    public R<Map<String, Object>> view(@PathVariable long id) {
        var u = CurrentUser.get();
        return R.ok(service.view(u.id(), id, u.hasRole("INSTRUCTOR") || u.hasRole("TRAIN_ADMIN")));
    }

    @PutMapping("/exam-records/{id}/answers")
    @RequireRole({"STUDENT"})
    public R<Void> save(@PathVariable long id, @Valid @RequestBody AnswerReq r) { service.saveAnswer(CurrentUser.id(), id, r.questionId(), r.answer()); return R.ok(null); }

    @PostMapping("/exam-records/{id}/switch")
    @RequireRole({"STUDENT"})
    public R<Map<String, Object>> switchScreen(@PathVariable long id) { return R.ok(service.switchScreen(CurrentUser.id(), id)); }

    @PostMapping("/exam-records/{id}/submit")
    @RequireRole({"STUDENT"})
    public R<Map<String, Object>> submit(@PathVariable long id) { return R.ok(service.submit(CurrentUser.id(), id, "MANUAL")); }

    @GetMapping("/exams/{id}/records")
    @RequireRole({"INSTRUCTOR", "TRAIN_ADMIN"})
    public R<List<Map<String, Object>>> records(@PathVariable long id) { return R.ok(service.records(id)); }

    @PutMapping("/answer-details/{id}/review")
    @RequireRole({"INSTRUCTOR"})
    public R<Map<String, Object>> review(@PathVariable long id, @Valid @RequestBody ReviewReq r) { return R.ok(service.reviewDetail(CurrentUser.id(), id, r.score())); }

    @PostMapping("/exams/{id}/publish-scores")
    @RequireRole({"INSTRUCTOR"})
    public R<Map<String, Object>> publishScores(@PathVariable long id) { return R.ok(service.publishScores(id)); }
}

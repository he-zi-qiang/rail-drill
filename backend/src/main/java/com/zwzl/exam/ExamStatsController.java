package com.zwzl.exam;

import com.zwzl.common.CurrentUser;
import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import com.zwzl.exam.service.ExamStatsService;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** 考试成绩统计（UC-13）：部门主管只统计本部门考生 */
@RestController
@RequestMapping("/api/stats")
@RequireRole({"INSTRUCTOR", "TRAIN_ADMIN", "DEPT_LEADER", "ADMIN"})
public class ExamStatsController {
    private final ExamStatsService service;
    public ExamStatsController(ExamStatsService service) { this.service = service; }

    @GetMapping("/exams")
    public R<List<Map<String, Object>>> exams() { return R.ok(service.exams(CurrentUser.get())); }

    @GetMapping("/exams/{examId}")
    public R<Map<String, Object>> stats(@PathVariable long examId) { return R.ok(service.stats(CurrentUser.get(), examId)); }
}

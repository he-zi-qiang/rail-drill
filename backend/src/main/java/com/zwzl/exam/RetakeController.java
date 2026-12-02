package com.zwzl.exam;

import com.zwzl.common.CurrentUser;
import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import com.zwzl.exam.service.RetakeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Map;

/** 补考（UC-19） */
@RestController
@RequestMapping("/api/exams")
public class RetakeController {
    private final RetakeService service;
    public RetakeController(RetakeService service) { this.service = service; }

    record RetakeReq(@NotBlank @Size(max = 128) String title, // 与 exam.title 列长度一致
                     @NotNull @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime startTime,
                     @NotNull @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime) {}

    @GetMapping("/{id}/retake-candidates")
    @RequireRole({"INSTRUCTOR", "TRAIN_ADMIN"})
    public R<Map<String, Object>> candidates(@PathVariable long id) { return R.ok(service.preview(id)); }

    @PostMapping("/{id}/retake")
    @RequireRole({"INSTRUCTOR"})
    public R<Map<String, Object>> create(@PathVariable long id, @Valid @RequestBody RetakeReq r) {
        return R.ok(service.create(CurrentUser.id(), id, r.title(), r.startTime(), r.endTime()));
    }
}

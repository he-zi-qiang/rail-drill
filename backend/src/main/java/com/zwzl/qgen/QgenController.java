package com.zwzl.qgen;

import com.zwzl.common.CurrentUser;
import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import com.zwzl.qgen.entity.AiQuestionTask;
import com.zwzl.qgen.service.QgenService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** AI 智能出题（M5，教员） */
@RestController
@RequestMapping("/api/ai/question-tasks")
@RequireRole({"INSTRUCTOR"})
public class QgenController {
    private final QgenService service;
    public QgenController(QgenService service) { this.service = service; }

    /** 修改后通过：字段为 null 表示不改；options 为 JSON 字符串 [{key,text}]，与人工录题一致 */
    record ApproveEditReq(@Size(max = 2000) String stem, String options, @Size(max = 64) String answer, @Size(max = 2000) String analysis,
                          @Min(1) @Max(3) Integer difficulty, Long kpId) {}

    record CreateReq(@NotNull Long kpId, @NotBlank String qType, @Min(1) @Max(10) int count, @Min(1) @Max(3) int difficulty) {}

    @PostMapping
    public R<AiQuestionTask> create(@Valid @RequestBody CreateReq r) { return R.ok(service.create(CurrentUser.id(), r.kpId(), r.qType(), r.count(), r.difficulty())); }

    @GetMapping
    public R<List<AiQuestionTask>> list() { return R.ok(service.list()); }

    @GetMapping("/{id}")
    public R<AiQuestionTask> get(@PathVariable long id) { return R.ok(service.get(id)); }

    /** 修改后通过：编辑 AI 题后按人工录题规则重新校验再入库，记 review_edited 标记 */
    @PutMapping("/questions/{id}/approve-with-edit")
    @RequireRole({"INSTRUCTOR", "ADMIN"})
    public R<Map<String, Object>> approveWithEdit(@PathVariable long id, @Valid @RequestBody ApproveEditReq r) {
        return R.ok(service.approveWithEdit(id, new QgenService.EditFields(r.stem(), r.options(), r.answer(), r.analysis(), r.difficulty(), r.kpId())));
    }

    @GetMapping("/stats")
    public R<Map<String, Object>> stats() { return R.ok(service.stats()); }
}

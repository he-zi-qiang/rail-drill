package com.zwzl.drill;

import com.zwzl.common.CurrentUser;
import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import com.zwzl.drill.service.DrillService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.*;

/** 演练接口（何梓强，M1），路径与《接口详细设计说明书》第 2 章一致 */
@RestController
@RequestMapping("/api/drill")
public class DrillController {
    private final DrillService service;
    public DrillController(DrillService service) { this.service = service; }

    record StartReq(@NotNull Long scriptId, @NotBlank @Pattern(regexp = "PRACTICE|ASSESS") String purpose, Long planId,
                    @Pattern(regexp = "AI|TREE") String mode) {}
    record TurnReq(@NotBlank String clientTurnId, @NotNull Integer turnNo, @Size(max = 200) String text, String optionId) {}
    record ConfirmReq(@DecimalMin("0") @DecimalMax("25") Double aiScore, String reason) {}

    @GetMapping("/scripts")
    public R<List<Map<String, Object>>> scripts() { return R.ok(service.scripts(CurrentUser.id())); }

    @GetMapping("/records")
    public R<List<Map<String, Object>>> myRecords() { return R.ok(service.myRecords(CurrentUser.id())); }

    @RequireRole({"STUDENT"})
    @PostMapping("/records")
    public R<Map<String, Object>> start(@Valid @RequestBody StartReq req) {
        return R.ok(service.start(CurrentUser.id(), req.scriptId(), req.purpose(), req.planId(), req.mode()));
    }

    @GetMapping("/records/all")
    @RequireRole({"INSTRUCTOR", "TRAIN_ADMIN", "DEPT_LEADER"})
    public R<List<Map<String, Object>>> all(@RequestParam(required = false) String status) { return R.ok(service.allRecords(status)); }

    @GetMapping("/records/{id}")
    public R<Map<String, Object>> run(@PathVariable long id) { return R.ok(service.run(CurrentUser.id(), id)); }

    /** 提交一轮，返回 SSE：action / state / delta / done */
    @PostMapping(value = "/records/{id}/turns", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter turn(@PathVariable long id, @Valid @RequestBody TurnReq req) throws Exception {
        DrillService.TurnResult t = service.turn(CurrentUser.id(), id, req.clientTurnId(), req.turnNo(), req.text(), req.optionId());
        SseEmitter e = new SseEmitter(120_000L);
        if (!t.duplicate()) {
            e.send(SseEmitter.event().name("action").data(Map.of("hits", t.hits(), "violations", t.violations(), "turnNo", t.turnNo())));
            if (t.newSeq() != null) e.send(SseEmitter.event().name("state").data(Map.of("nodeSeq", t.newSeq(), "title", t.newTitle(), "aiRole", t.speaker())));
            if (t.fallbackOptions() != null) e.send(SseEmitter.event().name("fallback").data(Map.of("mode", "TREE", "options", t.fallbackOptions())));
            String r = t.reply(); int half = Math.max(1, r.length() / 2);
            e.send(SseEmitter.event().name("delta").data(Map.of("speaker", t.speaker(), "text", r.substring(0, half))));
            e.send(SseEmitter.event().name("delta").data(Map.of("speaker", t.speaker(), "text", r.substring(half))));
        }
        e.send(SseEmitter.event().name("done").data(Map.of("turnNo", t.turnNo(), "finished", t.finished(), "duplicate", t.duplicate())));
        e.complete();
        return e;
    }

    @PostMapping("/records/{id}/finish")
    public R<Map<String, Object>> finish(@PathVariable long id) { return R.ok(service.finish(CurrentUser.id(), id)); }

    @GetMapping("/records/{id}/report")
    public R<Map<String, Object>> report(@PathVariable long id) { return R.ok(service.report(CurrentUser.get(), id)); }

    @RequireRole({"INSTRUCTOR"})
    @PutMapping("/records/{id}/confirm")
    public R<Map<String, Object>> confirm(@PathVariable long id, @Valid @RequestBody ConfirmReq req) {
        return R.ok(service.confirm(CurrentUser.id(), id, req.aiScore(), req.reason()));
    }
}

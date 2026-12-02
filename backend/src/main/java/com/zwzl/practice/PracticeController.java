package com.zwzl.practice;

import com.zwzl.common.CurrentUser;
import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import com.zwzl.practice.service.PracticeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/** UC-26 题库练习与错题本（学员） */
@RestController
@RequestMapping("/api/practice")
@RequireRole({"STUDENT"})
public class PracticeController {
    private final PracticeService service;
    public PracticeController(PracticeService service) { this.service = service; }

    record SessionReq(Long kpId, String qType, Integer count, String mode) {}
    record AnswerReq(@NotNull Long questionId, String answer, String sessionId) {}
    record MasteredReq(@NotNull Boolean mastered) {}

    /** 可练习的知识点：已审核题数、本人已练题数、正确率 */
    @GetMapping("/knowledge-points")
    public R<List<Map<String, Object>>> knowledgePoints() { return R.ok(service.knowledgePoints(CurrentUser.id())); }

    /** 随机抽题（不含答案）；mode=WRONG 时从本人错题本抽题 */
    @PostMapping("/sessions")
    public R<Map<String, Object>> session(@RequestBody(required = false) SessionReq r) {
        SessionReq q = r == null ? new SessionReq(null, null, null, null) : r;
        return R.ok(service.createSession(CurrentUser.id(), q.kpId(), q.qType(), q.count(), q.mode()));
    }

    /** 提交单题答案，即时判分 */
    @PostMapping("/answers")
    public R<Map<String, Object>> answer(@Valid @RequestBody AnswerReq r) {
        return R.ok(service.answer(CurrentUser.id(), r.questionId(), r.answer(), r.sessionId()));
    }

    @GetMapping("/wrong-book")
    public R<List<Map<String, Object>>> wrongBook(@RequestParam(required = false) Long kpId, @RequestParam(required = false) Integer mastered) {
        return R.ok(service.wrongBook(CurrentUser.id(), kpId, mastered));
    }

    /** 手动同步考试错题（查询错题本时也会自动同步） */
    @PostMapping("/wrong-book/sync")
    public R<Map<String, Object>> sync() { return R.ok(service.syncExamWrong(CurrentUser.id())); }

    @PutMapping("/wrong-book/{id}/mastered")
    public R<Map<String, Object>> mastered(@PathVariable long id, @Valid @RequestBody MasteredReq r) {
        return R.ok(service.setMastered(CurrentUser.id(), id, r.mastered()));
    }

    @DeleteMapping("/wrong-book/{id}")
    public R<Map<String, Object>> remove(@PathVariable long id) { return R.ok(service.remove(CurrentUser.id(), id)); }

    @GetMapping("/stats")
    public R<Map<String, Object>> stats() { return R.ok(service.stats(CurrentUser.id())); }
}

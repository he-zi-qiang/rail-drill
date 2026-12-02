package com.zwzl.kb;

import com.zwzl.ai.AiGateway;
import com.zwzl.ai.AiScene;
import com.zwzl.ai.AiUnavailableException;
import com.zwzl.common.CurrentUser;
import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import com.zwzl.kb.entity.KbChunk;
import com.zwzl.kb.entity.KbDocument;
import com.zwzl.kb.service.KbQaLogService;
import com.zwzl.kb.service.KbService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.*;

/** 规章知识库问答（M4） */
@RestController
@RequestMapping("/api/kb")
public class KbController {
    private final KbService kb;
    private final AiGateway ai;
    private final KbQaLogService qaLog;
    public KbController(KbService kb, AiGateway ai, KbQaLogService qaLog) { this.kb = kb; this.ai = ai; this.qaLog = qaLog; }

    record QaReq(@NotBlank @Size(max = 200) String question) {}
    record FeedbackReq(@NotNull Boolean useful) {}

    @GetMapping("/documents")
    public R<List<Map<String, Object>>> documents() {
        return R.ok(kb.documents().stream().map(d -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", d.getId()); m.put("docCode", d.getDocCode()); m.put("title", d.getTitle()); m.put("docType", d.getDocType());
            m.put("isSimulated", d.getIsSimulated()); m.put("parseStatus", d.getParseStatus()); m.put("chunkCount", kb.chunks(d.getId()).size());
            return m;
        }).toList());
    }

    @GetMapping("/documents/{id}/chunks")
    public R<List<KbChunk>> chunks(@PathVariable long id) { return R.ok(kb.chunks(id)); }

    @PostMapping("/documents")
    @RequireRole({"INSTRUCTOR", "ADMIN"})
    public R<Map<String, Object>> upload(@RequestParam MultipartFile file, @RequestParam String docCode, @RequestParam String title,
                                         @RequestParam(defaultValue = "true") boolean simulated, @RequestParam(defaultValue = "GENERAL") String sceneTag) throws Exception {
        KbDocument d = kb.upload(file.getOriginalFilename(), file.getBytes(), docCode, title, simulated, CurrentUser.id(), sceneTag);
        return R.ok(Map.of("id", d.getId(), "chunkCount", d.getChunkCount()));
    }

    @GetMapping("/clauses/{clauseCode}")
    public R<KbChunk> clause(@PathVariable String clauseCode) { return R.ok(kb.byClause(clauseCode)); }

    /**
     * 规章问答（SSE：citations / delta / done）。最高相关度低于阈值时拒答且不调用模型；模型不可用时直接给出条款原文。
     * 最终答案确定后（开始推送正文前）写问答日志，done 事件带 logId 供前端反馈；写日志失败时 logId 为 null，不影响问答。
     */
    @PostMapping(value = "/qa/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter qa(@Valid @RequestBody QaReq req) throws Exception {
        long uid = CurrentUser.id();
        long start = System.currentTimeMillis();
        SseEmitter e = new SseEmitter(60_000L);
        List<KbService.Hit> hits = kb.search(req.question(), 5);
        if (hits.isEmpty() || hits.get(0).score() < KbService.REFUSE_THRESHOLD) {
            Long logId = qaLog.record(uid, req.question(), hits, false, true, "REFUSE", System.currentTimeMillis() - start);
            e.send(SseEmitter.event().name("citations").data(List.of()));
            e.send(SseEmitter.event().name("delta").data(Map.of("text", "知识库中未找到相关规定。请换一种问法，或咨询教员。")));
            e.send(SseEmitter.event().name("done").data(done("REFUSED", logId)));
            e.complete(); return e;
        }
        List<Map<String, Object>> cites = new ArrayList<>();
        StringBuilder ctx = new StringBuilder();
        for (int i = 0; i < hits.size(); i++) {
            KbChunk c = hits.get(i).chunk();
            KbDocument d = kb.doc(c.getDocId());
            cites.add(Map.of("ref", "S" + (i + 1), "clauseCode", c.getClauseCode(), "doc", d.getTitle(), "articleNo", c.getArticleNo(),
                    "content", c.getContent(), "simulated", d.getIsSimulated() == 1));
            ctx.append("[S").append(i + 1).append("] ").append(d.getTitle()).append(" ").append(c.getArticleNo()).append("：").append(c.getContent()).append("\n");
        }
        e.send(SseEmitter.event().name("citations").data(cites));
        String answer; String mode; boolean refused = false;
        try {
            answer = ai.chat(AiScene.KB_QA, "你是城轨车站规章问答助手。只能依据给出的条款片段回答，每条结论后用 [S1] 这样的编号标注出处；片段中没有依据的内容回答“未找到明确规定”。回答不超过 200 字。",
                    "条款片段：\n" + ctx + "\n问题：" + req.question(), uid);
            if (!answer.matches("(?s).*\\[S\\d].*")) {
                refused = answer.contains("未找到明确规定");   // 模型判定无依据且未标注出处，按拒答统计
                answer += "\n（未找到明确出处，仅供参考）";
            }
            mode = "AI";
        } catch (AiUnavailableException ex) {
            answer = "AI 服务暂不可用，以下为检索到的相关条款原文：\n" + ctx; mode = "RETRIEVAL_ONLY";
        }
        Long logId = qaLog.record(uid, req.question(), hits, true, refused, "AI".equals(mode) ? "AI" : "RAW", System.currentTimeMillis() - start);
        for (int i = 0; i < answer.length(); i += 20) e.send(SseEmitter.event().name("delta").data(Map.of("text", answer.substring(i, Math.min(answer.length(), i + 20)))));
        e.send(SseEmitter.event().name("done").data(done(mode, logId)));
        e.complete();
        return e;
    }

    /** 问答反馈：useful=true 有用 / false 没用；只能反馈自己的提问，可改判 */
    @PutMapping("/qa-logs/{id}/feedback")
    public R<Map<String, Object>> feedback(@PathVariable long id, @Valid @RequestBody FeedbackReq req) {
        qaLog.feedback(id, CurrentUser.id(), req.useful());
        return R.ok(Map.of("id", id, "feedback", req.useful() ? 1 : -1));
    }

    private static Map<String, Object> done(String mode, Long logId) {
        Map<String, Object> m = new HashMap<>();
        m.put("mode", mode); m.put("logId", logId);   // logId 可能为 null，Map.of 不允许 null
        return m;
    }
}

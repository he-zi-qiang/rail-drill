package com.zwzl.kb;

import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import com.zwzl.kb.service.KbQaLogService;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/** 规章问答命中率统计（UC-15，教员 / 系统管理员） */
@RestController
@RequestMapping("/api/stats")
@RequireRole({"INSTRUCTOR", "ADMIN"})
public class KbStatsController {
    private final KbQaLogService qaLog;
    public KbStatsController(KbQaLogService qaLog) { this.qaLog = qaLog; }

    /** 近 days 天（1~365，默认 30）：总提问数、命中率、拒答率、AI/原文降级占比、好评率、每日趋势、条款 Top10、未命中问题 Top20 */
    @GetMapping("/kb")
    public R<Map<String, Object>> kb(@RequestParam(defaultValue = "30") int days) { return R.ok(qaLog.stats(days)); }
}

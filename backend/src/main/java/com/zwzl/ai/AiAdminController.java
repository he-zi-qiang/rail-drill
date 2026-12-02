package com.zwzl.ai;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.zwzl.ai.entity.AiCallLog;
import com.zwzl.ai.mapper.AiCallLogMapper;
import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import com.zwzl.system.entity.SysConfig;
import com.zwzl.system.mapper.SysConfigMapper;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/** AI 调用日志与故障演示开关（M8，系统管理员） */
@RestController
@RequestMapping("/api/ai")
@RequireRole("ADMIN")
public class AiAdminController {
    private final AiCallLogMapper logMapper;
    private final SysConfigMapper configMapper;
    public AiAdminController(AiCallLogMapper logMapper, SysConfigMapper configMapper) { this.logMapper = logMapper; this.configMapper = configMapper; }

    @GetMapping("/logs")
    public R<List<AiCallLog>> logs(@RequestParam(required = false) String scene, @RequestParam(required = false) String status) {
        return R.ok(logMapper.selectList(Wrappers.<AiCallLog>lambdaQuery()
                .eq(scene != null && !scene.isBlank(), AiCallLog::getSceneCode, scene)
                .eq(status != null && !status.isBlank(), AiCallLog::getStatus, status)
                .orderByDesc(AiCallLog::getId).last("LIMIT 200")));
    }

    @GetMapping("/config")
    public R<Map<String, Boolean>> config() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        for (String k : List.of("ai.fault.primary", "ai.fault.all")) {
            SysConfig c = configMapper.selectOne(Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigKey, k));
            m.put(k, c != null && "true".equals(c.getConfigValue()));
        }
        return R.ok(m);
    }

    @PutMapping("/config")
    public R<Map<String, Boolean>> setConfig(@RequestBody Map<String, Boolean> body) {
        body.forEach((k, v) -> {
            if (!List.of("ai.fault.primary", "ai.fault.all").contains(k)) return;
            SysConfig c = configMapper.selectOne(Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigKey, k));
            c.setConfigValue(String.valueOf(Boolean.TRUE.equals(v)));
            configMapper.updateById(c);
        });
        return config();
    }
}

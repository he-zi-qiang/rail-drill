package com.zwzl.common;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 健康检查，前后端联通验证用 */
@RestController
public class PingController {
    @GetMapping("/api/ping")
    public R<Map<String, String>> ping() {
        return R.ok(Map.of("service", "rail-drill", "status", "UP"));
    }
}

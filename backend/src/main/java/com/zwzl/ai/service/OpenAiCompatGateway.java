package com.zwzl.ai.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zwzl.ai.AiGateway;
import com.zwzl.ai.AiScene;
import com.zwzl.ai.AiUnavailableException;
import com.zwzl.ai.entity.AiCallLog;
import com.zwzl.ai.mapper.AiCallLogMapper;
import com.zwzl.common.BizException;
import com.zwzl.common.ErrorCode;
import com.zwzl.system.entity.SysConfig;
import com.zwzl.system.mapper.SysConfigMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 基于 OpenAI 兼容接口的网关实现（M8）。
 * - 模型名以 deepseek 开头走 DeepSeek，其余走阿里云百炼；未配置 Key 的提供方直接跳过；
 * - DeepSeek 关闭思考模式（thinking.type=disabled），百炼传 enable_thinking=false；
 * - 每个模型只调用一次、按场景设超时；同一提供方连续失败 3 次熔断 60 秒；
 * - 故障开关 ai.fault.primary 跳过主模型，ai.fault.all 直接失败；每用户每场景每分钟限 20 次；
 * - 每次调用写 ai_call_log（只存摘要，不存原文）。
 */
@Service
public class OpenAiCompatGateway implements AiGateway {
    private static final int BREAK_AFTER = 3;
    private static final int RATE_PER_MINUTE = 20;

    private final AiCallLogMapper logMapper;
    private final SysConfigMapper configMapper;
    private final ObjectMapper om;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private final Map<String, int[]> failCount = new ConcurrentHashMap<>();
    private final Map<String, Long> openUntil = new ConcurrentHashMap<>();
    private final Map<String, Deque<Long>> rate = new ConcurrentHashMap<>();

    @Value("${app.ai.deepseek.base-url:https://api.deepseek.com}") private String dsUrl;
    @Value("${app.ai.deepseek.api-key:}") private String dsKey;
    @Value("${app.ai.bailian.base-url:https://dashscope.aliyuncs.com/compatible-mode/v1}") private String blUrl;
    @Value("${app.ai.bailian.api-key:}") private String blKey;

    public OpenAiCompatGateway(AiCallLogMapper logMapper, SysConfigMapper configMapper, ObjectMapper om) {
        this.logMapper = logMapper; this.configMapper = configMapper; this.om = om;
    }

    @Override
    public String chat(AiScene scene, String system, String user, Long userId) {
        return call(scene, system, user, userId, false);
    }

    @Override
    public Map<String, Object> structured(AiScene scene, String system, String user, Long userId) {
        String content = call(scene, system, user, userId, true);
        try { return om.readValue(content, new TypeReference<>() {}); }
        catch (Exception e) { throw new AiUnavailableException("JSON 解析失败"); }
    }

    private String call(AiScene scene, String system, String user, Long userId, boolean needJson) {
        checkRate(userId, scene);
        if (flag("ai.fault.all")) { log(scene, userId, "-", "-", 0, "FAILED", 0, "故障演示开关：全部模型不可用"); throw new AiUnavailableException("故障演示：全部模型不可用"); }
        List<String> chain = scene.chain;
        for (int level = 0; level < chain.size(); level++) {
            String model = chain.get(level);
            boolean deepseek = model.startsWith("deepseek");
            String provider = deepseek ? "deepseek" : "bailian";
            String key = deepseek ? dsKey : blKey;
            if (level == 0 && flag("ai.fault.primary")) { log(scene, userId, provider, model, 0, "FAILED", level, "故障演示：主模型不可用"); continue; }
            if (key == null || key.isBlank()) { log(scene, userId, provider, model, 0, "FAILED", level, "未配置 API Key"); continue; }
            if (openUntil.getOrDefault(provider, 0L) > System.currentTimeMillis()) continue;
            long t0 = System.currentTimeMillis();
            try {
                String content = request(deepseek ? dsUrl : blUrl, key, model, deepseek, scene, system, user, needJson);
                if (content == null || content.isBlank()) throw new IllegalStateException("空内容");
                if (needJson) om.readTree(content);              // 结构化输出先校验能否解析
                failCount.remove(provider);
                log(scene, userId, provider, model, (int) (System.currentTimeMillis() - t0), level == 0 ? "SUCCESS" : "FALLBACK", level, digest(content));
                return content;
            } catch (Exception e) {
                int n = failCount.computeIfAbsent(provider, k -> new int[1])[0] += 1;
                if (n >= BREAK_AFTER) { openUntil.put(provider, System.currentTimeMillis() + 60_000); failCount.remove(provider); }
                log(scene, userId, provider, model, (int) (System.currentTimeMillis() - t0), "FAILED", level, digest(e.getMessage()));
            }
        }
        throw new AiUnavailableException("模型链全部失败");
    }

    private String request(String base, String key, String model, boolean deepseek, AiScene scene, String system, String user, boolean json) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("messages", List.of(Map.of("role", "system", "content", system), Map.of("role", "user", "content", user)));
        body.put("temperature", scene.temperature);
        if (deepseek) body.put("thinking", Map.of("type", "disabled"));
        else body.put("enable_thinking", false);
        if (json) {
            body.put("response_format", Map.of("type", "json_object"));
            if (deepseek) body.put("max_tokens", 2048);
        }
        HttpRequest req = HttpRequest.newBuilder(URI.create(base.replaceAll("/$", "") + "/chat/completions"))
                .timeout(Duration.ofSeconds(scene.timeoutSeconds))
                .header("Content-Type", "application/json").header("Authorization", "Bearer " + key)
                .POST(HttpRequest.BodyPublishers.ofString(om.writeValueAsString(body))).build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) throw new IllegalStateException("HTTP " + resp.statusCode());
        JsonNode n = om.readTree(resp.body());
        return n.path("choices").path(0).path("message").path("content").asText(null);
    }

    private void checkRate(Long userId, AiScene scene) {
        if (userId == null) return;
        Deque<Long> q = rate.computeIfAbsent(userId + ":" + scene, k -> new ArrayDeque<>());
        long now = System.currentTimeMillis();
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() > 60_000) q.pollFirst();
            if (q.size() >= RATE_PER_MINUTE) throw new BizException(ErrorCode.AI_RATE_LIMITED);
            q.addLast(now);
        }
    }

    private boolean flag(String key) {
        SysConfig c = configMapper.selectOne(Wrappers.<SysConfig>lambdaQuery().eq(SysConfig::getConfigKey, key));
        return c != null && "true".equalsIgnoreCase(c.getConfigValue());
    }

    private void log(AiScene scene, Long userId, String provider, String model, int ms, String status, int level, String resp) {
        AiCallLog l = new AiCallLog();
        l.setSceneCode(scene.name()); l.setUserId(userId); l.setProvider(provider); l.setModel(model); l.setLatencyMs(ms);
        l.setStatus(status); l.setFallbackLevel(level); l.setResponseDigest(resp); l.setCreateTime(LocalDateTime.now());
        logMapper.insert(l);
    }

    private static String digest(String s) { return s == null ? null : s.length() > 120 ? s.substring(0, 120) + "…" : s; }
}

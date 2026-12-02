package com.zwzl.drill.service;

import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/** 会话存储。V0.5 单实例内存实现；应用重启后由 DrillService 从数据库重建 */
@Component
public class DrillSessionStore {
    private final Map<Long, DrillSession> map = new ConcurrentHashMap<>();

    public DrillSession getOrLoad(Long recordId, Supplier<DrillSession> loader) {
        return map.computeIfAbsent(recordId, k -> loader.get());
    }

    public void put(Long recordId, DrillSession s) { map.put(recordId, s); }

    public void remove(Long recordId) { map.remove(recordId); }
}

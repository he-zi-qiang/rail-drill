package com.zwzl.common.auth;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 令牌存储：令牌 → 登录用户，有效期 12 小时（单实例内存实现，多实例部署时换 Redis） */
@Component
public class TokenStore {
    private static final long TTL_SECONDS = 12 * 3600;
    private record Entry(LoginUser user, Instant expireAt) {}
    private final Map<String, Entry> tokens = new ConcurrentHashMap<>();
    /** userId → 该用户的全部令牌，用于停用用户/角色时整体撤销（令牌缓存了角色与数据范围） */
    private final Map<Long, Set<String>> byUser = new ConcurrentHashMap<>();

    public String issue(LoginUser user) {
        String token = UUID.randomUUID().toString().replace("-", "");
        tokens.put(token, new Entry(user, Instant.now().plusSeconds(TTL_SECONDS)));
        // 在 compute 内添加，避免与 unindex 清空集合并发时令牌落入已移除的集合
        byUser.compute(user.id(), (k, s) -> { if (s == null) s = ConcurrentHashMap.newKeySet(); s.add(token); return s; });
        return token;
    }

    public Optional<LoginUser> get(String token) {
        Entry e = token == null ? null : tokens.get(token);
        if (e == null) return Optional.empty();
        if (e.expireAt().isBefore(Instant.now())) { revoke(token); return Optional.empty(); }
        return Optional.of(e.user());
    }

    public void revoke(String token) {
        if (token == null) return;
        Entry e = tokens.remove(token);
        if (e != null) unindex(e.user().id(), token);
    }

    /** 撤销某用户的全部令牌（停用用户、停用其角色或修改数据范围后，强制重新登录） */
    public void revokeUser(long userId) {
        Set<String> set = byUser.remove(userId);
        if (set != null) set.forEach(tokens::remove);
    }

    private void unindex(long userId, String token) {
        // computeIfPresent 保证移除与清空集合原子进行
        byUser.computeIfPresent(userId, (k, s) -> { s.remove(token); return s.isEmpty() ? null : s; });
    }
}

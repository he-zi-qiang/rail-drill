package com.zwzl.common.auth;

import java.util.List;

/** 登录用户上下文（M3） */
public record LoginUser(long id, String username, String realName, List<String> roles, Long deptId, String dataScope) {
    public boolean hasRole(String role) { return roles.contains(role); }
    public String role() { return roles.isEmpty() ? "" : roles.get(0); }
}

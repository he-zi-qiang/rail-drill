package com.zwzl.common;

import com.zwzl.common.auth.LoginUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.*;

/** 部门数据范围：主管可见本部门及全部下级部门，管理员、培训管理员、教员不限 */
@Component
public class DeptScope {
    private final JdbcTemplate jdbc;
    public DeptScope(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** 返回可见部门编号；null 表示不限 */
    public Set<Long> visible(LoginUser me) {
        if (me.hasRole("ADMIN") || me.hasRole("TRAIN_ADMIN") || me.hasRole("INSTRUCTOR")) return null;
        Set<Long> out = new HashSet<>();
        if (!me.hasRole("DEPT_LEADER") || me.deptId() == null) return out;
        Map<Long, List<Long>> children = new HashMap<>();
        jdbc.query("SELECT id, parent_id FROM sys_dept", rs -> { children.computeIfAbsent(rs.getLong("parent_id"), k -> new ArrayList<>()).add(rs.getLong("id")); });
        Deque<Long> todo = new ArrayDeque<>(List.of(me.deptId()));
        while (!todo.isEmpty()) { Long d = todo.pop(); if (out.add(d)) todo.addAll(children.getOrDefault(d, List.of())); }
        return out;
    }

    public static boolean covers(Set<Long> visible, Long deptId) { return visible == null || (deptId != null && visible.contains(deptId)); }
}

package com.zwzl.system.service;

import com.zwzl.common.BizException;
import com.zwzl.common.ErrorCode;
import com.zwzl.common.auth.TokenStore;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** 角色与菜单权限（M3 UC-04）：角色列表、数据范围与启停、角色菜单分配、按角色生成菜单 */
@Service
public class MenuService {
    /** 系统管理员角色必须保留的菜单路径，防止把自己锁在外面 */
    static final String ADMIN_KEEP_PATH = "/system/roles";
    private final JdbcTemplate jdbc;
    private final TokenStore tokens;
    public MenuService(JdbcTemplate jdbc, TokenStore tokens) { this.jdbc = jdbc; this.tokens = tokens; }

    public List<Map<String, Object>> roles() {
        return jdbc.queryForList("SELECT r.id, r.role_code roleCode, r.role_name roleName, r.data_scope dataScope, r.status, "
                + "(SELECT COUNT(*) FROM sys_user_role ur JOIN sys_user u ON ur.user_id = u.id WHERE ur.role_id = r.id AND u.deleted = 0) userCount, "
                + "(SELECT COUNT(*) FROM sys_role_menu rm JOIN sys_menu m ON rm.menu_id = m.id WHERE rm.role_id = r.id AND m.menu_type <> 'M') menuCount "
                + "FROM sys_role r ORDER BY r.id");
    }

    public void updateRole(long id, String dataScope, Integer status) {
        Map<String, Object> r = role(id);
        if (status != null && status == 0 && "ADMIN".equals(r.get("role_code"))) throw new BizException(ErrorCode.ROLE_ADMIN_PROTECTED);
        if (dataScope != null) jdbc.update("UPDATE sys_role SET data_scope = ? WHERE id = ?", dataScope, id);
        if (status != null) jdbc.update("UPDATE sys_role SET status = ? WHERE id = ?", status == 1 ? 1 : 0, id);
        // 令牌里缓存了角色与数据范围：角色启停或数据范围变更后，撤销拥有该角色用户的令牌，令其重新登录生效
        if (dataScope != null || status != null) {
            jdbc.queryForList("SELECT user_id FROM sys_user_role WHERE role_id = ?", Long.class, id).forEach(tokens::revokeUser);
        }
    }

    /** 全部菜单（树） */
    public List<Map<String, Object>> menuTree() {
        List<Map<String, Object>> all = jdbc.queryForList("SELECT id, parent_id parentId, menu_name menuName, path, icon, perms, menu_type menuType, sort FROM sys_menu ORDER BY sort, id");
        Map<Long, Map<String, Object>> byId = new LinkedHashMap<>();
        for (Map<String, Object> m : all) {
            Map<String, Object> n = new LinkedHashMap<>(m);
            n.put("label", m.get("menuName"));
            n.put("children", new ArrayList<Map<String, Object>>());
            byId.put(((Number) m.get("id")).longValue(), n);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> n : byId.values()) {
            Map<String, Object> p = byId.get(((Number) n.get("parentId")).longValue());
            if (p == null) roots.add(n); else children(p).add(n);
        }
        return roots;
    }

    /** 角色已分配的菜单（只返回叶子，目录由前端树的半选状态体现） */
    public List<Long> roleMenuIds(long roleId) {
        role(roleId);
        return jdbc.queryForList("SELECT rm.menu_id FROM sys_role_menu rm JOIN sys_menu m ON rm.menu_id = m.id WHERE rm.role_id = ? AND m.menu_type <> 'M' ORDER BY m.sort, m.id", Long.class, roleId);
    }

    /** 覆盖式分配菜单：自动补齐所选菜单的上级目录 */
    @Transactional
    public int assignMenus(long roleId, Collection<Long> menuIds) {
        Map<String, Object> r = role(roleId);
        Map<Long, Long> parentOf = new HashMap<>();
        Map<Long, String> pathOf = new HashMap<>();
        jdbc.query("SELECT id, parent_id, path FROM sys_menu", rs -> {
            parentOf.put(rs.getLong("id"), rs.getLong("parent_id"));
            pathOf.put(rs.getLong("id"), rs.getString("path"));
        });
        Set<Long> ids = new LinkedHashSet<>();
        for (Long id : menuIds) {
            if (id == null) continue;
            if (!parentOf.containsKey(id)) throw new BizException(ErrorCode.PARAM_INVALID);
            Long cur = id;
            while (cur != null && cur != 0 && ids.add(cur)) cur = parentOf.get(cur);
        }
        if ("ADMIN".equals(r.get("role_code")) && ids.stream().noneMatch(i -> ADMIN_KEEP_PATH.equals(pathOf.get(i))))
            throw new BizException(ErrorCode.ROLE_ADMIN_PROTECTED);
        jdbc.update("DELETE FROM sys_role_menu WHERE role_id = ?", roleId);
        for (Long id : ids) jdbc.update("INSERT INTO sys_role_menu(role_id, menu_id) VALUES (?, ?)", roleId, id);
        return ids.size();
    }

    /**
     * 当前用户菜单，结构与前端 mock/menus.js 的 roleMenus[role] 一致：
     * 顶级菜单 {title, path, icon}，目录 {group, items:[{title, path, icon}]}；多角色取并集（同一路径只保留第一次出现）。
     */
    public List<Map<String, Object>> userMenus(long userId) {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT DISTINCT m.id, m.parent_id parentId, m.menu_name menuName, m.path, m.icon, m.menu_type menuType, m.sort "
                + "FROM sys_user_role ur JOIN sys_role r ON ur.role_id = r.id AND r.status = 1 "
                + "JOIN sys_role_menu rm ON rm.role_id = r.id JOIN sys_menu m ON m.id = rm.menu_id "
                + "WHERE ur.user_id = ? AND m.menu_type = 'C' ORDER BY m.sort, m.id", userId);
        Map<Long, Map<String, Object>> dirs = new HashMap<>();
        jdbc.query("SELECT id, menu_name, sort FROM sys_menu WHERE menu_type = 'M'", rs -> {
            Map<String, Object> d = new HashMap<>();
            d.put("name", rs.getString("menu_name")); d.put("sort", rs.getInt("sort"));
            dirs.put(rs.getLong("id"), d);
        });
        // 先按顶级排序键（顶级菜单用自身 sort，目录下菜单用目录 sort）分组，保证顺序与目录排序一致
        Map<String, Map<String, Object>> groups = new LinkedHashMap<>();
        List<Object[]> top = new ArrayList<>(); // {sort, id, node}
        Set<String> seenPaths = new HashSet<>();
        for (Map<String, Object> m : rows) {
            String path = (String) m.get("path");
            if (path == null || !seenPaths.add(path)) continue;
            Map<String, Object> item = item(m);
            Map<String, Object> dir = dirs.get(((Number) m.get("parentId")).longValue());
            if (dir == null) {
                top.add(new Object[]{((Number) m.get("sort")).intValue(), ((Number) m.get("id")).longValue(), item});
            } else {
                String key = "M" + m.get("parentId");
                Map<String, Object> g = groups.get(key);
                if (g == null) {
                    g = new LinkedHashMap<>();
                    g.put("group", dir.get("name"));
                    g.put("items", new ArrayList<Map<String, Object>>());
                    groups.put(key, g);
                    top.add(new Object[]{(Integer) dir.get("sort"), ((Number) m.get("parentId")).longValue(), g});
                }
                children(g, "items").add(item);
            }
        }
        top.sort(Comparator.<Object[]>comparingInt(o -> (Integer) o[0]).thenComparingLong(o -> (Long) o[1]));
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object[] o : top) {
            @SuppressWarnings("unchecked") Map<String, Object> node = (Map<String, Object>) o[2];
            out.add(node);
        }
        return out;
    }

    private static Map<String, Object> item(Map<String, Object> m) {
        Map<String, Object> it = new LinkedHashMap<>();
        it.put("title", m.get("menuName")); it.put("path", m.get("path")); it.put("icon", m.get("icon"));
        return it;
    }

    private Map<String, Object> role(long id) {
        List<Map<String, Object>> r = jdbc.queryForList("SELECT id, role_code FROM sys_role WHERE id = ?", id);
        if (r.isEmpty()) throw new BizException(ErrorCode.NOT_FOUND);
        return r.get(0);
    }

    private static List<Map<String, Object>> children(Map<String, Object> n) { return children(n, "children"); }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> children(Map<String, Object> n, String key) { return (List<Map<String, Object>>) n.get(key); }
}

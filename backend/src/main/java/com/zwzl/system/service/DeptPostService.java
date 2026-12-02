package com.zwzl.system.service;

import com.zwzl.common.BizException;
import com.zwzl.common.ErrorCode;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Types;
import java.util.*;

/** 部门与岗位管理（M3 UC-05）：部门树增删改（逻辑删除），岗位参数维护 */
@Service
public class DeptPostService {
    private final JdbcTemplate jdbc;
    public DeptPostService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** 部门树：未删除部门，带负责人姓名与直属用户数 */
    public List<Map<String, Object>> deptTree() {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT d.id, d.parent_id parentId, d.dept_name deptName, d.dept_type deptType, d.leader_user_id leaderUserId, "
                + "lu.real_name leaderName, d.sort, (SELECT COUNT(*) FROM sys_user u WHERE u.dept_id = d.id AND u.deleted = 0) userCount "
                + "FROM sys_dept d LEFT JOIN sys_user lu ON d.leader_user_id = lu.id WHERE d.deleted = 0 ORDER BY d.sort, d.id");
        Map<Long, Map<String, Object>> byId = new LinkedHashMap<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> n = new LinkedHashMap<>(r);
            n.put("label", r.get("deptName"));
            n.put("type", r.get("deptType"));
            n.put("children", new ArrayList<Map<String, Object>>());
            byId.put(((Number) r.get("id")).longValue(), n);
        }
        List<Map<String, Object>> roots = new ArrayList<>();
        for (Map<String, Object> n : byId.values()) {
            Map<String, Object> p = byId.get(((Number) n.get("parentId")).longValue());
            if (p == null) roots.add(n);
            else {
                @SuppressWarnings("unchecked") List<Map<String, Object>> c = (List<Map<String, Object>>) p.get("children");
                c.add(n);
            }
        }
        return roots;
    }

    public long createDept(long parentId, String name, String type, Long leaderUserId, int sort) {
        if (parentId != 0) requireDept(parentId);
        checkLeader(leaderUserId);
        KeyHolder kh = new GeneratedKeyHolder();
        jdbc.update(con -> {
            PreparedStatement ps = con.prepareStatement("INSERT INTO sys_dept(parent_id, dept_name, dept_type, leader_user_id, sort) VALUES (?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS);
            ps.setLong(1, parentId); ps.setString(2, name); ps.setString(3, type);
            if (leaderUserId == null) ps.setNull(4, Types.BIGINT); else ps.setLong(4, leaderUserId);
            ps.setInt(5, sort);
            return ps;
        }, kh);
        Number key = kh.getKey();
        return key == null ? 0 : key.longValue();
    }

    public void updateDept(long id, long parentId, String name, String type, Long leaderUserId, int sort) {
        requireDept(id);
        if (parentId != 0) {
            requireDept(parentId);
            // 上级不能是自身或自身的下级
            long cur = parentId;
            for (int guard = 0; cur != 0 && guard < 100; guard++) {
                if (cur == id) throw new BizException(ErrorCode.DEPT_PARENT_INVALID);
                List<Long> p = jdbc.queryForList("SELECT parent_id FROM sys_dept WHERE id = ?", Long.class, cur);
                cur = p.isEmpty() || p.get(0) == null ? 0 : p.get(0);
            }
        }
        checkLeader(leaderUserId);
        jdbc.update("UPDATE sys_dept SET parent_id = ?, dept_name = ?, dept_type = ?, leader_user_id = ?, sort = ? WHERE id = ?", parentId, name, type, leaderUserId, sort, id);
    }

    /** 逻辑删除：有未删除下级或仍有用户时拒绝 */
    public void deleteDept(long id) {
        requireDept(id);
        Long sub = jdbc.queryForObject("SELECT COUNT(*) FROM sys_dept WHERE parent_id = ? AND deleted = 0", Long.class, id);
        if (sub != null && sub > 0) throw new BizException(ErrorCode.DEPT_HAS_CHILDREN);
        Long users = jdbc.queryForObject("SELECT COUNT(*) FROM sys_user WHERE dept_id = ? AND deleted = 0", Long.class, id);
        if (users != null && users > 0) throw new BizException(ErrorCode.DEPT_HAS_USERS);
        jdbc.update("UPDATE sys_dept SET deleted = 1 WHERE id = ?", id);
    }

    public List<Map<String, Object>> posts() {
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT p.id, p.post_code postCode, p.post_name postName, p.cert_valid_months certValidMonths, "
                + "p.exam_pass_score examPassScore, p.drill_pass_score drillPassScore, "
                + "(SELECT COUNT(*) FROM sys_user u WHERE u.post_id = p.id AND u.deleted = 0) userCount FROM sys_post p ORDER BY p.id");
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> r : rows) {
            Map<String, Object> m = new LinkedHashMap<>(r);
            m.put("name", r.get("postName")); // 兼容前端 mock/system.js 的 postList 字段
            out.add(m);
        }
        return out;
    }

    public void updatePost(long id, String name, int certValidMonths, BigDecimal examPass, BigDecimal drillPass) {
        int n = jdbc.update("UPDATE sys_post SET post_name = ?, cert_valid_months = ?, exam_pass_score = ?, drill_pass_score = ? WHERE id = ?",
                name, certValidMonths, examPass, drillPass, id);
        if (n == 0) throw new BizException(ErrorCode.NOT_FOUND);
    }

    private void requireDept(long id) {
        Long c = jdbc.queryForObject("SELECT COUNT(*) FROM sys_dept WHERE id = ? AND deleted = 0", Long.class, id);
        if (c == null || c == 0) throw new BizException(ErrorCode.NOT_FOUND);
    }

    private void checkLeader(Long userId) {
        if (userId == null) return;
        Long c = jdbc.queryForObject("SELECT COUNT(*) FROM sys_user WHERE id = ? AND deleted = 0", Long.class, userId);
        if (c == null || c == 0) throw new BizException(ErrorCode.PARAM_INVALID);
    }
}

package com.zwzl.system;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.zwzl.common.BizException;
import com.zwzl.common.CurrentUser;
import com.zwzl.common.DetailedBizException;
import com.zwzl.common.ErrorCode;
import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import com.zwzl.common.auth.TokenStore;
import com.zwzl.common.entity.SysDeptLite;
import com.zwzl.common.mapper.SysDeptLiteMapper;
import com.zwzl.system.entity.SysUser;
import com.zwzl.system.mapper.SysUserMapper;
import com.zwzl.system.mapper.SysUserRoleMapper;
import com.zwzl.system.service.AuthService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;

/** 用户管理（M3，系统管理员） */
@RestController
@RequestMapping("/api/system")
@RequireRole("ADMIN")
public class UserController {
    private final SysUserMapper userMapper;
    private final SysUserRoleMapper roleMapper;
    private final SysDeptLiteMapper deptMapper;
    private final AuthService auth;
    private final JdbcTemplate jdbc;
    private final TokenStore tokens;

    public UserController(SysUserMapper userMapper, SysUserRoleMapper roleMapper, SysDeptLiteMapper deptMapper, AuthService auth, JdbcTemplate jdbc, TokenStore tokens) {
        this.userMapper = userMapper; this.roleMapper = roleMapper; this.deptMapper = deptMapper; this.auth = auth; this.jdbc = jdbc; this.tokens = tokens;
    }

    record CreateReq(@NotBlank @Size(max = 32) String username, @NotBlank @Size(max = 32) String realName, Long deptId, Long postId,
                     @NotBlank @Pattern(regexp = "ADMIN|TRAIN_ADMIN|INSTRUCTOR|STUDENT|DEPT_LEADER") String role,
                     @NotBlank @Size(min = 6, max = 32) String password) {}

    @GetMapping("/users")
    public R<List<Map<String, Object>>> users() {
        return R.ok(userMapper.selectList(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getDeleted, 0).orderByAsc(SysUser::getId)).stream().map(u -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", String.valueOf(u.getId())); m.put("username", u.getUsername()); m.put("realName", u.getRealName());
            m.put("deptId", u.getDeptId()); m.put("dept", Optional.ofNullable(u.getDeptId()).map(deptMapper::selectById).map(SysDeptLite::getDeptName).orElse(""));
            m.put("postId", u.getPostId()); m.put("roles", roleMapper.roleCodes(u.getId())); m.put("status", u.getStatus());
            m.put("locked", u.getLockUntil() != null && u.getLockUntil().isAfter(LocalDateTime.now()));
            return m;
        }).toList());
    }

    @PostMapping("/users")
    public R<Map<String, Object>> create(@Valid @RequestBody CreateReq req) {
        if (userMapper.selectCount(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, req.username())) > 0) throw new BizException(ErrorCode.USERNAME_EXISTS);
        // 外键校验：部门须存在且未删除，岗位须存在
        if (req.deptId() != null && jdbc.queryForObject("SELECT COUNT(*) FROM sys_dept WHERE id = ? AND deleted = 0", Long.class, req.deptId()) == 0)
            throw new DetailedBizException(ErrorCode.PARAM_INVALID, "部门不存在或已删除");
        if (req.postId() != null && jdbc.queryForObject("SELECT COUNT(*) FROM sys_post WHERE id = ?", Long.class, req.postId()) == 0)
            throw new DetailedBizException(ErrorCode.PARAM_INVALID, "岗位不存在");
        SysUser u = new SysUser();
        u.setUsername(req.username()); u.setRealName(req.realName()); u.setDeptId(req.deptId()); u.setPostId(req.postId());
        u.setPassword(auth.encode(req.password())); u.setStatus(1); u.setLoginFailCount(0); u.setDeleted(0);
        userMapper.insert(u);
        jdbc.update("INSERT INTO sys_user_role(user_id, role_id) SELECT ?, id FROM sys_role WHERE role_code = ?", u.getId(), req.role());
        return R.ok(Map.of("id", u.getId()));
    }

    @PutMapping("/users/{id}/status")
    public R<Void> status(@PathVariable long id, @RequestParam int status) {
        SysUser u = userMapper.selectById(id);
        if (u == null) throw new BizException(ErrorCode.NOT_FOUND);
        if (status != 1) {
            // 防止管理员把自己或最后一个可用管理员停用，导致系统无人可管
            if (id == CurrentUser.id()) throw new DetailedBizException(ErrorCode.PARAM_INVALID, "不能停用当前登录的自己");
            if (roleMapper.roleCodes(id).contains("ADMIN") && u.getStatus() != null && u.getStatus() == 1) {
                Long others = jdbc.queryForObject("SELECT COUNT(DISTINCT u.id) FROM sys_user u JOIN sys_user_role ur ON ur.user_id = u.id "
                        + "JOIN sys_role r ON r.id = ur.role_id WHERE r.role_code = 'ADMIN' AND r.status = 1 AND u.status = 1 AND u.deleted = 0 AND u.id <> ?", Long.class, id);
                if (others == null || others == 0) throw new DetailedBizException(ErrorCode.ROLE_ADMIN_PROTECTED, "不能停用最后一个启用的系统管理员");
            }
        }
        u.setStatus(status == 1 ? 1 : 0); u.setLockUntil(null); u.setLoginFailCount(0);
        userMapper.updateById(u);
        // 停用后立即撤销其全部令牌，避免有效期内继续访问
        if (status != 1) tokens.revokeUser(id);
        return R.ok(null);
    }

    @GetMapping("/students")
    @RequireRole({"INSTRUCTOR", "TRAIN_ADMIN", "ADMIN"})
    public R<List<Map<String, Object>>> students() {
        return R.ok(jdbc.queryForList("SELECT u.id, u.real_name realName, u.dept_id deptId, d.dept_name dept, u.post_id postId FROM sys_user u JOIN sys_user_role r ON u.id = r.user_id "
                + "LEFT JOIN sys_dept d ON u.dept_id = d.id WHERE r.role_id = 4 AND u.deleted = 0 AND u.status = 1 ORDER BY u.id"));
    }

    @GetMapping("/depts")
    public R<List<SysDeptLite>> depts() {
        // 排除已逻辑删除的部门（部门增删改见 DeptPostController）
        return R.ok(deptMapper.selectList(Wrappers.<SysDeptLite>query().eq("deleted", 0).orderByAsc("sort").orderByAsc("id")));
    }
}

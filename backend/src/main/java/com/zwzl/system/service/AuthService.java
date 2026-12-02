package com.zwzl.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.zwzl.common.BizException;
import com.zwzl.common.ErrorCode;
import com.zwzl.common.auth.LoginUser;
import com.zwzl.common.auth.TokenStore;
import com.zwzl.system.entity.SysUser;
import com.zwzl.system.mapper.SysUserMapper;
import com.zwzl.system.mapper.SysUserRoleMapper;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Map;

/** 登录（M3）：BCrypt 校验，连续失败 5 次锁定 15 分钟 */
@Service
public class AuthService {
    static final int MAX_FAIL = 5;
    static final int LOCK_MINUTES = 15;
    private final SysUserMapper userMapper;
    private final SysUserRoleMapper roleMapper;
    private final TokenStore tokens;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AuthService(SysUserMapper userMapper, SysUserRoleMapper roleMapper, TokenStore tokens) {
        this.userMapper = userMapper; this.roleMapper = roleMapper; this.tokens = tokens;
    }

    public Map<String, Object> login(String username, String password) {
        SysUser u = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username).eq(SysUser::getDeleted, 0));
        if (u == null || u.getStatus() == 0) throw new BizException(ErrorCode.LOGIN_FAILED);
        LocalDateTime now = LocalDateTime.now();
        if (u.getLockUntil() != null && u.getLockUntil().isAfter(now)) throw new BizException(ErrorCode.ACCOUNT_LOCKED);
        if (!encoder.matches(password, u.getPassword())) {
            int fails = (u.getLoginFailCount() == null ? 0 : u.getLoginFailCount()) + 1;
            u.setLoginFailCount(fails >= MAX_FAIL ? 0 : fails);
            if (fails >= MAX_FAIL) u.setLockUntil(now.plusMinutes(LOCK_MINUTES));
            userMapper.updateById(u);
            if (fails >= MAX_FAIL) throw new BizException(ErrorCode.ACCOUNT_LOCKED);
            throw new BizException(ErrorCode.LOGIN_FAILED);
        }
        u.setLoginFailCount(0); u.setLockUntil(null);
        userMapper.updateById(u);
        LoginUser lu = new LoginUser(u.getId(), u.getUsername(), u.getRealName(), roleMapper.roleCodes(u.getId()),
                u.getDeptId(), roleMapper.dataScope(u.getId()));
        return Map.of("token", tokens.issue(lu), "user", me(lu));
    }

    public Map<String, Object> me(LoginUser lu) {
        return Map.of("id", String.valueOf(lu.id()), "username", lu.username(), "realName", lu.realName(),
                "roles", lu.roles(), "deptId", lu.deptId() == null ? "" : lu.deptId(), "dataScope", lu.dataScope() == null ? "SELF" : lu.dataScope());
    }

    public String encode(String raw) { return encoder.encode(raw); }
}

package com.zwzl.system.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.zwzl.system.entity.SysUser;
import com.zwzl.system.mapper.SysUserMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** 演示数据中的占位密码在启动时统一设为演示密码（见 README“演示账号”），只处理占位值 */
@Component
public class DemoPasswordInitializer implements ApplicationRunner {
    private final SysUserMapper userMapper;
    private final AuthService auth;
    @Value("${app.demo-password:Rail@2026}") private String demoPassword;

    public DemoPasswordInitializer(SysUserMapper userMapper, AuthService auth) { this.userMapper = userMapper; this.auth = auth; }

    @Override
    public void run(org.springframework.boot.ApplicationArguments args) {
        for (SysUser u : userMapper.selectList(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getPassword, "TO_BE_SET_BY_M3"))) {
            u.setPassword(auth.encode(demoPassword));
            userMapper.updateById(u);
        }
    }
}

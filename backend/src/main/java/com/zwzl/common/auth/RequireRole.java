package com.zwzl.common.auth;

import java.lang.annotation.*;

/** 接口角色校验：当前用户拥有任一角色即可访问；可标在类或方法上 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {
    String[] value();
}

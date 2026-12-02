package com.zwzl.common;

import com.zwzl.common.auth.LoginUser;

/** 当前请求的登录用户，由 AuthInterceptor 写入 */
public final class CurrentUser {
    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();
    private CurrentUser() {}

    public static void set(LoginUser u) { HOLDER.set(u); }
    public static void clear() { HOLDER.remove(); }
    public static LoginUser get() {
        LoginUser u = HOLDER.get();
        if (u == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        return u;
    }
    public static long id() { return get().id(); }
    public static LoginUser getOrNull() { return HOLDER.get(); }
}

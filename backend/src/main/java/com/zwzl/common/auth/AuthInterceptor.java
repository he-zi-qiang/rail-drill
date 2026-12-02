package com.zwzl.common.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zwzl.common.CurrentUser;
import com.zwzl.common.ErrorCode;
import com.zwzl.common.R;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

/** 鉴权拦截器：校验 Authorization: Bearer <token>，再按 @RequireRole 校验角色 */
@Component
public class AuthInterceptor implements HandlerInterceptor {
    private final TokenStore tokens;
    private final ObjectMapper om;
    public AuthInterceptor(TokenStore tokens, ObjectMapper om) { this.tokens = tokens; this.om = om; }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) throws Exception {
        if ("OPTIONS".equals(req.getMethod()) || !(handler instanceof HandlerMethod hm)) return true;
        String h = req.getHeader("Authorization");
        String token = h != null && h.startsWith("Bearer ") ? h.substring(7) : null;
        var user = tokens.get(token);
        if (user.isEmpty()) return deny(resp, ErrorCode.UNAUTHORIZED);
        CurrentUser.set(user.get());
        RequireRole rr = hm.getMethodAnnotation(RequireRole.class);
        if (rr == null) rr = hm.getBeanType().getAnnotation(RequireRole.class);
        if (rr != null && Arrays.stream(rr.value()).noneMatch(user.get()::hasRole)) return deny(resp, ErrorCode.FORBIDDEN);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse resp, Object handler, Exception ex) { CurrentUser.clear(); }

    private boolean deny(HttpServletResponse resp, ErrorCode code) throws Exception {
        resp.setContentType("application/json;charset=UTF-8");
        resp.getWriter().write(om.writeValueAsString(R.fail(code)));
        return false;
    }
}

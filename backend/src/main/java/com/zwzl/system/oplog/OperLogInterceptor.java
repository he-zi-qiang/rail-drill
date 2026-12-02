package com.zwzl.system.oplog;

import com.zwzl.common.CurrentUser;
import com.zwzl.common.auth.LoginUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.StringJoiner;

/**
 * 操作日志拦截器（M3 UC-06）：记录 /api/** 的 POST/PUT/DELETE 到 sys_oper_log。
 * 注册顺序排在鉴权拦截器之后（见 OperLogConfig），preHandle 时 CurrentUser 已写入，把用户 id 存进 request attribute，
 * 避免 AuthInterceptor.afterCompletion 清理 ThreadLocal 后取不到；登录接口未经鉴权，user_id 为空。
 * 写日志失败只打印警告，不影响业务。
 */
@Component
public class OperLogInterceptor implements HandlerInterceptor {
    static final String ATTR_START = "operLog.start";
    static final String ATTR_USER = "operLog.userId";
    /** 由 OperLogResultAdvice 写入：响应体 R.code */
    static final String ATTR_CODE = "operLog.code";
    private static final Set<String> METHODS = Set.of("POST", "PUT", "DELETE");
    private static final Logger log = LoggerFactory.getLogger(OperLogInterceptor.class);
    private final JdbcTemplate jdbc;
    public OperLogInterceptor(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) {
        if (!METHODS.contains(req.getMethod())) return true;
        // 异步请求二次分派时保留首次开始时间
        if (req.getAttribute(ATTR_START) == null) req.setAttribute(ATTR_START, System.currentTimeMillis());
        LoginUser u = CurrentUser.getOrNull();
        if (u != null) req.setAttribute(ATTR_USER, u.id());
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest req, HttpServletResponse resp, Object handler, Exception ex) {
        Object start = req.getAttribute(ATTR_START);
        if (start == null) return;
        try {
            String uri = req.getRequestURI();
            Object code = req.getAttribute(ATTR_CODE);
            boolean ok = ex == null && resp.getStatus() < 400 && (code == null || Integer.valueOf(0).equals(code));
            int cost = (int) Math.min(Integer.MAX_VALUE, System.currentTimeMillis() - (Long) start);
            jdbc.update("INSERT INTO sys_oper_log(user_id, module, action, request_uri, params_digest, result, cost_ms) VALUES (?, ?, ?, ?, ?, ?, ?)",
                    req.getAttribute(ATTR_USER), cut(module(uri), 32), cut(req.getMethod() + " " + uri, 64), cut(uri, 255),
                    digest(req.getQueryString()), ok ? 1 : 0, cost);
        } catch (Exception e) {
            log.warn("写操作日志失败：{}", e.getMessage());
        }
    }

    /** 模块取 URI 第二段：/api/system/roles -> system */
    static String module(String uri) {
        String[] seg = uri.split("/");
        // seg[0] 为空串，seg[1] = api
        return seg.length > 2 ? seg[2] : (seg.length > 1 ? seg[1] : "");
    }

    /** 参数摘要：query string 去掉名字或值中含 password 的参数，截断 500 */
    static String digest(String query) {
        if (query == null || query.isEmpty()) return null;
        StringJoiner sj = new StringJoiner("&");
        for (String kv : query.split("&")) {
            String plain;
            try { plain = URLDecoder.decode(kv, StandardCharsets.UTF_8); } catch (Exception e) { plain = kv; }
            if (plain.toLowerCase().contains("password")) continue;
            sj.add(plain);
        }
        String s = sj.toString();
        return s.isEmpty() ? null : cut(s, 500);
    }

    static String cut(String s, int max) { return s == null || s.length() <= max ? s : s.substring(0, max); }
}

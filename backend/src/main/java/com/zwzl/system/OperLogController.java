package com.zwzl.system;

import com.zwzl.common.R;
import com.zwzl.common.auth.RequireRole;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

/** 操作日志查询（M3 UC-06，系统管理员）；日志由 oplog.OperLogInterceptor 写入 */
@RestController
@RequestMapping("/api/system")
@RequireRole("ADMIN")
public class OperLogController {
    private final JdbcTemplate jdbc;
    public OperLogController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @GetMapping("/oper-logs")
    public R<Map<String, Object>> list(@RequestParam(required = false) String module, @RequestParam(required = false) Long userId,
                                       @RequestParam(required = false) Integer result,
                                       @RequestParam(defaultValue = "1") int page, @RequestParam(defaultValue = "20") int size) {
        int p = Math.max(1, page), s = Math.min(200, Math.max(1, size));
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> args = new ArrayList<>();
        if (module != null && !module.isBlank()) { where.append(" AND l.module = ?"); args.add(module.trim()); }
        if (userId != null) { where.append(" AND l.user_id = ?"); args.add(userId); }
        if (result != null) { where.append(" AND l.result = ?"); args.add(result); }
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM sys_oper_log l" + where, Long.class, args.toArray());
        List<Object> pageArgs = new ArrayList<>(args);
        pageArgs.add(s); pageArgs.add((p - 1) * s);
        List<Map<String, Object>> list = jdbc.queryForList("SELECT l.id, l.user_id userId, u.username, u.real_name realName, l.module, l.action, l.request_uri requestUri, "
                + "l.params_digest paramsDigest, l.result, l.cost_ms costMs, DATE_FORMAT(l.create_time, '%Y-%m-%d %H:%i:%s') createTime "
                + "FROM sys_oper_log l LEFT JOIN sys_user u ON l.user_id = u.id" + where + " ORDER BY l.id DESC LIMIT ? OFFSET ?", pageArgs.toArray());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("total", total == null ? 0 : total);
        out.put("list", list);
        return R.ok(out);
    }

    /** 已出现过的模块，供筛选下拉 */
    @GetMapping("/oper-logs/modules")
    public R<List<String>> modules() {
        return R.ok(jdbc.queryForList("SELECT DISTINCT module FROM sys_oper_log WHERE module IS NOT NULL ORDER BY module", String.class));
    }
}

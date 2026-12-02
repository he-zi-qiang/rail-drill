package com.zwzl.dashboard;

import com.zwzl.common.CurrentUser;
import com.zwzl.common.R;
import com.zwzl.common.auth.LoginUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.*;

/** 工作台（按角色统计）与站内消息 */
@RestController
@RequestMapping("/api")
public class DashboardController {
    private final JdbcTemplate jdbc;
    public DashboardController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    private static final List<String> NOTICES = List.of(
            "本系统属桌面推演，不计入实战演练次数和比例。",
            "站名“明德路站”“文华路站”与《车站应急处置预案（教学模拟）》均为教学模拟数据。",
            "理论考试及格且考核演练经教员确认并达到岗位及格线，方可获得上岗资格证。");

    @GetMapping("/dashboard")
    public R<Map<String, Object>> dashboard() {
        LoginUser u = CurrentUser.get();
        String role = u.role();
        Map<String, Object> d = switch (role) {
            case "STUDENT" -> student(u.id());
            case "INSTRUCTOR" -> instructor();
            case "TRAIN_ADMIN" -> trainAdmin();
            case "DEPT_LEADER" -> leader(u.deptId());
            default -> admin();
        };
        d.put("notices", NOTICES);
        return R.ok(d);
    }

    private Map<String, Object> student(long uid) {
        long practice = n("SELECT COUNT(*) FROM drill_record WHERE user_id=? AND purpose='PRACTICE'", uid);
        Map<String, Object> last = one("SELECT d.final_score s, d.rule_score r, s.title t FROM drill_record d JOIN drill_script s ON d.script_id=s.id WHERE d.user_id=? AND d.status IN ('SCORED','CONFIRMED') ORDER BY d.id DESC LIMIT 1", uid);
        Map<String, Object> plan = one("SELECT e.plan_id p FROM training_enroll e JOIN training_plan t ON e.plan_id=t.id WHERE e.user_id=? AND e.status='APPROVED' AND t.status<>'FINISHED' ORDER BY e.id DESC LIMIT 1", uid);
        long used = plan == null ? 0 : n("SELECT COUNT(*) FROM drill_record WHERE user_id=? AND plan_id=? AND purpose='ASSESS' AND fallback_node_seq IS NULL", uid, plan.get("p"));
        long certs = n("SELECT COUNT(*) FROM certificate WHERE user_id=? AND status IN ('VALID','EXPIRING')", uid);
        List<Map<String, Object>> todos = new ArrayList<>();
        for (Map<String, Object> e : jdbc.queryForList("SELECT e.id, e.title, e.end_time, r.status FROM exam_candidate c JOIN exam e ON c.exam_id=e.id LEFT JOIN exam_record r ON r.exam_id=e.id AND r.user_id=c.user_id WHERE c.user_id=? AND NOW() BETWEEN e.start_time AND e.end_time AND (r.status IS NULL OR r.status='ANSWERING')", uid))
            todos.add(todo("考试", "danger", String.valueOf(e.get("title")), "截止 " + e.get("end_time") + (e.get("status") == null ? "，尚未开始" : "，作答中"), "进入考试", "/practice"));
        for (Map<String, Object> r : jdbc.queryForList("SELECT d.id, s.title FROM drill_record d JOIN drill_script s ON d.script_id=s.id WHERE d.user_id=? AND d.status='RUNNING' ORDER BY d.id DESC LIMIT 3", uid))
            todos.add(todo("演练", "primary", r.get("title") + " · 进行中", "记录 " + r.get("id"), "继续", "/drill/run/" + r.get("id")));
        for (Map<String, Object> r : jdbc.queryForList("SELECT d.id, s.title, d.attempt_no FROM drill_record d JOIN drill_script s ON d.script_id=s.id WHERE d.user_id=? AND d.purpose='ASSESS' AND d.status='SCORED'", uid))
            todos.add(todo("考核演练", "warning", r.get("title") + " · 第 " + r.get("attempt_no") + " 次考核待教员确认", "确认后计入资格评定", "看报告", "/drill/report/" + r.get("id")));
        for (Map<String, Object> r : jdbc.queryForList("SELECT t.title, e.status, e.reject_reason FROM training_enroll e JOIN training_plan t ON e.plan_id=t.id WHERE e.user_id=? AND e.status IN ('PENDING','REJECTED') ORDER BY e.id DESC LIMIT 2", uid))
            todos.add(todo("报名", "PENDING".equals(r.get("status")) ? "info" : "danger", "报名“" + r.get("title") + "”" + ("PENDING".equals(r.get("status")) ? "待审批" : "被驳回"), r.get("reject_reason") == null ? "" : "原因：" + r.get("reject_reason"), "查看", "/cert/enroll"));
        for (Map<String, Object> r : jdbc.queryForList("SELECT cert_no, expire_date FROM certificate WHERE user_id=? AND status='EXPIRING'", uid))
            todos.add(todo("证书", "warning", "证书 " + r.get("cert_no") + " 即将到期", "到期日 " + r.get("expire_date") + "，请报名复训", "去报名", "/cert/enroll"));
        List<Map<String, Object>> trend = jdbc.queryForList("SELECT DATE_FORMAT(start_at,'%m-%d') x, COALESCE(final_score, rule_score) y FROM (SELECT * FROM drill_record WHERE user_id=? AND status IN ('SCORED','CONFIRMED') ORDER BY id DESC LIMIT 6) t ORDER BY id", uid);
        return dash(List.of(
                card("练习演练", practice, "次", "不限次数，不计入资格评定", "VideoPlay", "#1f5fbf"),
                card("最近演练得分", last == null ? "—" : last.get("s") == null ? last.get("r") : last.get("s"), "分", last == null ? "还没有完成的演练" : last.get("t") + (last.get("s") == null ? " · 规则分，AI 分待补" : ""), "TrendCharts", "#16a34a"),
                card("考核剩余次数", plan == null ? "—" : Math.max(0, 2 - used), "次", plan == null ? "没有已通过的培训报名" : "每个计划最多 2 次，已用 " + used + " 次", "Flag", "#d97706"),
                card("有效证书", certs, "张", "含即将到期", "Medal", "#7c3aed")), todos,
                trend("近 6 次演练得分", trend, "得分", 80));
    }

    private Map<String, Object> instructor() {
        long q = n("SELECT COUNT(*) FROM question WHERE source='AI' AND review_status='PENDING' AND deleted=0");
        long dr = n("SELECT COUNT(*) FROM drill_record WHERE status='SCORED' AND (purpose='ASSESS' OR ai_score_status='PENDING')");
        long ex = n("SELECT COUNT(*) FROM exam_record WHERE status='REVIEWING'");
        long kb = n("SELECT COUNT(*) FROM kb_chunk");
        List<Map<String, Object>> todos = new ArrayList<>();
        if (q > 0) todos.add(todo("出题审核", "warning", q + " 道 AI 生成的题待审核", "审核通过后才能组卷", "去审核", "/qgen/review"));
        if (dr > 0) todos.add(todo("演练确认", "danger", dr + " 条演练成绩待确认或待给沟通分", "考核成绩确认后计入资格评定", "去确认", "/drill/records"));
        if (ex > 0) todos.add(todo("阅卷", "primary", ex + " 份答卷有简答题待复核", "复核完成后才能发布成绩", "去复核", "/exam/manage"));
        return dash(List.of(card("待审核 AI 题", q, "道", "审核通过后才可组卷", "MagicStick", "#d97706"), card("待确认演练", dr, "条", "确认或给分后生效", "Stamp", "#dc2626"),
                card("待复核答卷", ex, "份", "简答题 AI 初评后复核", "EditPen", "#1f5fbf"), card("规章条款", kb, "条", "知识库切片总数", "Document", "#16a34a")),
                todos, trend("近 7 天演练次数", daily("SELECT DATE(start_at) d, COUNT(*) c FROM drill_record WHERE start_at >= ? GROUP BY DATE(start_at)"), "演练次数", null));
    }

    private Map<String, Object> trainAdmin() {
        long pend = n("SELECT COUNT(*) FROM training_enroll WHERE status='PENDING'");
        long plans = n("SELECT COUNT(*) FROM training_plan WHERE status IN ('ENROLLING','IN_PROGRESS')");
        long exp = n("SELECT COUNT(*) FROM certificate WHERE status='EXPIRING'");
        long valid = n("SELECT COUNT(*) FROM certificate WHERE status IN ('VALID','EXPIRING')");
        List<Map<String, Object>> todos = new ArrayList<>();
        if (pend > 0) todos.add(todo("报名审批", "warning", pend + " 条报名待审批", "", "去审批", "/cert/plans"));
        if (exp > 0) todos.add(todo("证书", "danger", exp + " 张证书 30 天内到期", "已向学员和部门主管发送提醒", "查看", "/cert/certificates"));
        return dash(List.of(card("待审批报名", pend, "条", "", "Calendar", "#d97706"), card("进行中计划", plans, "个", "报名中或培训中", "Notebook", "#1f5fbf"),
                card("即将到期证书", exp, "张", "30 天内", "Warning", "#dc2626"), card("有效证书", valid, "张", "含即将到期", "Medal", "#16a34a")),
                todos, trend("近 7 天演练次数", daily("SELECT DATE(start_at) d, COUNT(*) c FROM drill_record WHERE start_at >= ? GROUP BY DATE(start_at)"), "演练次数", null));
    }

    private Map<String, Object> leader(Long deptId) {
        long stu = n("SELECT COUNT(*) FROM sys_user u JOIN sys_user_role r ON u.id=r.user_id WHERE r.role_id=4 AND u.dept_id=?", deptId);
        long valid = n("SELECT COUNT(*) FROM certificate c JOIN sys_user u ON c.user_id=u.id WHERE u.dept_id=? AND c.status IN ('VALID','EXPIRING')", deptId);
        long exp = n("SELECT COUNT(*) FROM certificate c JOIN sys_user u ON c.user_id=u.id WHERE u.dept_id=? AND c.status='EXPIRING'", deptId);
        long drills = n("SELECT COUNT(*) FROM drill_record d JOIN sys_user u ON d.user_id=u.id WHERE u.dept_id=?", deptId);
        List<Map<String, Object>> todos = new ArrayList<>();
        for (Map<String, Object> r : jdbc.queryForList("SELECT u.real_name n, c.expire_date e FROM certificate c JOIN sys_user u ON c.user_id=u.id WHERE u.dept_id=? AND c.status='EXPIRING'", deptId))
            todos.add(todo("证书", "warning", r.get("n") + " 的证书即将到期", "到期日 " + r.get("e"), "查看", "/cert/certificates"));
        return dash(List.of(card("本部门学员", stu, "人", "", "User", "#1f5fbf"), card("有效证书", valid, "张", "本部门", "Medal", "#16a34a"),
                card("即将到期", exp, "张", "30 天内", "Warning", "#dc2626"), card("演练次数", drills, "次", "本部门累计", "VideoPlay", "#d97706")),
                todos, trend("近 7 天本部门演练次数", daily("SELECT DATE(d.start_at) d, COUNT(*) c FROM drill_record d JOIN sys_user u ON d.user_id=u.id WHERE d.start_at >= ? AND u.dept_id=" + deptId + " GROUP BY DATE(d.start_at)"), "演练次数", null));
    }

    private Map<String, Object> admin() {
        long users = n("SELECT COUNT(*) FROM sys_user WHERE deleted=0");
        long locked = n("SELECT COUNT(*) FROM sys_user WHERE lock_until > NOW()");
        long calls = n("SELECT COUNT(*) FROM ai_call_log WHERE create_time >= CURDATE()");
        long bad = n("SELECT COUNT(*) FROM ai_call_log WHERE create_time >= CURDATE() AND status IN ('FAILED','FALLBACK')");
        List<Map<String, Object>> todos = new ArrayList<>();
        if (locked > 0) todos.add(todo("账号", "warning", locked + " 个账号因连续登录失败被锁定", "可在用户管理中解锁", "去处理", "/system/users"));
        for (Map<String, Object> c : jdbc.queryForList("SELECT config_key k FROM sys_config WHERE config_key LIKE 'ai.fault.%' AND config_value='true'"))
            todos.add(todo("故障开关", "danger", "故障演示开关 " + c.get("k") + " 处于打开状态", "演示结束后请关闭", "去关闭", "/ai/logs"));
        return dash(List.of(card("用户", users, "个", "", "User", "#1f5fbf"), card("锁定账号", locked, "个", "连续失败 5 次锁定 15 分钟", "Lock", "#dc2626"),
                card("今日 AI 调用", calls, "次", "", "Cpu", "#16a34a"), card("今日失败/切换", bad, "次", "含主模型失败后切备用", "Warning", "#d97706")),
                todos, trend("近 7 天 AI 调用次数", daily("SELECT DATE(create_time) d, COUNT(*) c FROM ai_call_log WHERE create_time >= ? GROUP BY DATE(create_time)"), "调用次数", null));
    }

    // ---------- 站内消息 ----------
    @GetMapping("/messages")
    public R<Map<String, Object>> messages() {
        long uid = CurrentUser.id();
        return R.ok(Map.of("unread", n("SELECT COUNT(*) FROM sys_message WHERE receiver_id=? AND read_flag=0", uid),
                "list", jdbc.queryForList("SELECT id, biz_type bizType, title, content, read_flag readFlag, DATE_FORMAT(create_time,'%Y-%m-%d %H:%i') createTime FROM sys_message WHERE receiver_id=? ORDER BY id DESC LIMIT 50", uid)));
    }

    @PutMapping("/messages/{id}/read")
    public R<Void> read(@PathVariable long id) { jdbc.update("UPDATE sys_message SET read_flag=1 WHERE id=? AND receiver_id=?", id, CurrentUser.id()); return R.ok(null); }

    @PutMapping("/messages/read-all")
    public R<Void> readAll() { jdbc.update("UPDATE sys_message SET read_flag=1 WHERE receiver_id=?", CurrentUser.id()); return R.ok(null); }

    // ---------- 工具 ----------
    private long n(String sql, Object... args) { Long v = jdbc.queryForObject(sql, Long.class, args); return v == null ? 0 : v; }
    private Map<String, Object> one(String sql, Object... args) { var l = jdbc.queryForList(sql, args); return l.isEmpty() ? null : l.get(0); }
    private static Map<String, Object> card(String label, Object value, String unit, String sub, String icon, String color) {
        Map<String, Object> m = new LinkedHashMap<>(); m.put("label", label); m.put("value", value); m.put("unit", unit); m.put("sub", sub); m.put("icon", icon); m.put("color", color); return m;
    }
    private static Map<String, Object> todo(String type, String level, String title, String desc, String action, String to) {
        return Map.of("type", type, "level", level, "title", title, "desc", desc, "action", action, "to", to);
    }
    private static Map<String, Object> dash(List<Map<String, Object>> cards, List<Map<String, Object>> todos, Map<String, Object> trend) {
        Map<String, Object> m = new LinkedHashMap<>(); m.put("cards", cards); m.put("todos", todos); m.put("trend", trend); return m;
    }
    private static Map<String, Object> trend(String title, List<Map<String, Object>> rows, String name, Integer markLine) {
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("title", title); t.put("x", rows.stream().map(r -> String.valueOf(r.get("x"))).toList());
        t.put("series", List.of(Map.of("name", name, "data", rows.stream().map(r -> r.get("y")).toList())));
        if (markLine != null) t.put("markLine", markLine);
        return t;
    }
    /** 近 7 天按日计数，没有数据的日期补 0 */
    private List<Map<String, Object>> daily(String sql) {
        LocalDate from = LocalDate.now().minusDays(6);
        Map<String, Object> got = new HashMap<>();
        jdbc.queryForList(sql, from).forEach(r -> got.put(String.valueOf(r.get("d")), r.get("c")));
        List<Map<String, Object>> out = new ArrayList<>();
        for (int i = 0; i < 7; i++) { LocalDate d = from.plusDays(i); out.add(Map.of("x", d.toString().substring(5), "y", got.getOrDefault(d.toString(), 0))); }
        return out;
    }
}

package com.zwzl.common;

/** 错误码：1xxxx 通用、2xxxx 权限、3xxxx 题库考试、4xxxx 演练资格、5xxxx 知识库出题、6xxxx AI 网关 */
public enum ErrorCode {
    SYSTEM_ERROR(10000, "系统繁忙，请稍后再试"),
    PARAM_INVALID(10001, "参数不合法"),
    NOT_FOUND(10004, "数据不存在"),
    UNAUTHORIZED(20001, "未登录或登录已过期"),
    LOGIN_FAILED(20002, "用户名或密码错误"),
    ACCOUNT_LOCKED(20004, "连续登录失败 5 次，账号已锁定 15 分钟"),
    USERNAME_EXISTS(20005, "用户名已存在"),
    FORBIDDEN(20003, "无权访问"),
    QUESTION_NOT_ENOUGH(30001, "符合条件的已审核题目数量不足，无法随机组卷"),
    PAPER_LOCKED(30002, "试卷已被考试引用，不能修改"),
    EXAM_NOT_IN_WINDOW(31001, "不在考试时间范围内"),
    EXAM_NOT_CANDIDATE(31002, "你不在本场考试的考生名单中"),
    EXAM_ALREADY_SUBMITTED(31003, "已交卷"),
    EXAM_REVIEW_PENDING(31004, "还有简答题未复核，不能发布成绩"),
    DRILL_ATTEMPTS_EXCEEDED(40001, "本培训计划考核次数已用完"),
    DRILL_TURN_CONFLICT(40902, "上一轮尚未处理完，请稍后再试"),
    DRILL_TURN_NO_INVALID(40903, "轮次号不连续"),
    DRILL_NOT_RUNNING(40004, "演练已结束"),
    DRILL_SCRIPT_NOT_PUBLISHED(40002, "剧本未发布"),
    DRILL_NOT_ENROLLED(40003, "未报名该培训计划或报名未通过"),
    DRILL_AI_SCORE_PENDING(40005, "AI 沟通分待补，请先给出沟通分"),
    DRILL_STATUS_INVALID(40006, "当前状态不允许该操作"),
    DRILL_SCRIPT_NO_NODES(40007, "剧本没有剧情节点，请先完善剧本"),
    DRILL_SCRIPT_INVALID(40008, "剧本内容校验未通过"),
    DRILL_PLAN_NOT_IN_PROGRESS(40009, "培训计划不在进行中，暂不能考核"),
    ENROLL_STATUS_INVALID(41004, "报名状态不允许该操作"),
    CERT_ALREADY_VALID(41005, "已持有该岗位的有效证书"),
    ENROLL_NOT_OPEN(41006, "该培训计划不在报名时间内"),
    ENROLL_EXISTS(41007, "已报名该培训计划"),
    ENROLL_POST_MISMATCH(41008, "该培训计划不面向你的岗位"),
    CERT_EXAM_NOT_PASSED(41001, "理论考试未及格"),
    CERT_DRILL_NOT_CONFIRMED(41002, "演练考核成绩待教员确认"),
    CERT_DRILL_BELOW_PASS(41003, "演练成绩未达岗位及格线"),
    KB_PARSE_FAILED(50001, "文档解析失败或未识别到条款，请上传可提取文本的 PDF 或按“第X条”排版的文本"),
    QGEN_NO_SOURCE(50002, "该知识点没有关联的规章条款，无法出题"),
    AI_UNAVAILABLE(60001, "AI 服务暂不可用，已降级处理"),
    AI_RATE_LIMITED(60002, "调用过于频繁，请稍后再试"),
    // 第 15 周新增：系统管理 201xx、补考 311xx、题库练习 312xx、AI 出题审核 501xx
    DEPT_HAS_CHILDREN(20101, "该部门下还有下级部门，不能删除"),
    DEPT_HAS_USERS(20102, "该部门下还有用户，不能删除"),
    DEPT_PARENT_INVALID(20103, "上级部门不能是自身或其下级部门"),
    ROLE_ADMIN_PROTECTED(20104, "系统管理员角色不能停用，且必须保留“角色与权限”菜单"),
    RETAKE_SCORE_NOT_PUBLISHED(31101, "原考试成绩尚未发布，不能发起补考"),
    RETAKE_NO_CANDIDATE(31102, "没有需要补考的考生（均已及格或已在补考名单中）"),
    PRACTICE_NO_QUESTION(31201, "没有符合条件的可练习题目，请调整知识点或题型"),
    PRACTICE_QUESTION_UNAVAILABLE(31202, "题目不存在或未通过审核"),
    PRACTICE_WRONG_BOOK_EMPTY(31203, "错题本中没有待巩固的题目"),
    QGEN_ALREADY_REVIEWED(50101, "该题目已审核，不能重复审核"),
    QGEN_NOT_AI_QUESTION(50102, "只有 AI 生成的题目可以在此审核"),
    QGEN_EDIT_INVALID(50103, "修改后的题目未通过校验");

    private final int code;
    private final String msg;
    ErrorCode(int code, String msg) { this.code = code; this.msg = msg; }
    public int code() { return code; }
    public String msg() { return msg; }
}

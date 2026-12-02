package com.zwzl.common;

/** 带具体原因的业务异常：msg 返回给前端展示（如剧本校验的逐条错误） */
public class DetailedBizException extends BizException {
    private final String detail;
    public DetailedBizException(ErrorCode code, String detail) { super(code); this.detail = detail; }
    @Override public String getMessage() { return getErrorCode().msg() + "：" + detail; }
    public String detail() { return detail; }
}

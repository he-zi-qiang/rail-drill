package com.zwzl.common;

/** 业务异常，由 GlobalExceptionHandler 统一转换为 R */
public class BizException extends RuntimeException {
    private final ErrorCode errorCode;
    public BizException(ErrorCode errorCode) { super(errorCode.msg()); this.errorCode = errorCode; }
    public ErrorCode getErrorCode() { return errorCode; }
}

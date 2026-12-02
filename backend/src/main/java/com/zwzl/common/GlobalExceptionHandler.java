package com.zwzl.common;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** 全局异常处理：业务错误 HTTP 200 + code≠0；轮次冲突 409 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(BizException.class)
    public ResponseEntity<R<Void>> biz(BizException e) {
        boolean conflict = e.getErrorCode() == ErrorCode.DRILL_TURN_CONFLICT || e.getErrorCode() == ErrorCode.DRILL_TURN_NO_INVALID;
        return ResponseEntity.status(conflict ? HttpStatus.CONFLICT : HttpStatus.OK).contentType(MediaType.APPLICATION_JSON).body(R.fail(e.getErrorCode()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public R<Void> invalid(MethodArgumentNotValidException e) {
        String msg = e.getBindingResult().getFieldErrors().stream()
                .map(f -> f.getField() + " " + f.getDefaultMessage()).findFirst().orElse("参数不合法");
        return R.fail(ErrorCode.PARAM_INVALID.code(), msg);
    }

    /** BizException 带详细原因时（如剧本校验）把原因放进 msg */
    @ExceptionHandler(DetailedBizException.class)
    public R<Void> detailed(DetailedBizException e) { return R.fail(e.getErrorCode().code(), e.getMessage()); }

    @ExceptionHandler({org.springframework.web.HttpRequestMethodNotSupportedException.class, org.springframework.web.servlet.resource.NoResourceFoundException.class})
    public R<Void> notFound(Exception e) { return R.fail(ErrorCode.NOT_FOUND); }

    @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
    public R<Void> badBody(Exception e) { return R.fail(ErrorCode.PARAM_INVALID); }

    /** 兜底：意外异常记录日志，返回统一格式，不暴露堆栈 */
    @ExceptionHandler(Exception.class)
    public R<Void> unexpected(Exception e) {
        org.slf4j.LoggerFactory.getLogger(GlobalExceptionHandler.class).error("未处理的异常", e);
        return R.fail(ErrorCode.SYSTEM_ERROR);
    }
}

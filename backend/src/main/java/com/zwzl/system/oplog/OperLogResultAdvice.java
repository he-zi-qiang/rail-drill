package com.zwzl.system.oplog;

import com.zwzl.common.R;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/** 记下响应体 R.code 供操作日志判断成功/失败（业务错误是 HTTP 200 + code≠0）；不修改响应体 */
@RestControllerAdvice
public class OperLogResultAdvice implements ResponseBodyAdvice<Object> {
    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) { return true; }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType contentType,
                                  Class<? extends HttpMessageConverter<?>> converterType, ServerHttpRequest request, ServerHttpResponse response) {
        if (body instanceof R<?> r && request instanceof ServletServerHttpRequest sr) {
            sr.getServletRequest().setAttribute(OperLogInterceptor.ATTR_CODE, r.code());
        }
        return body;
    }
}

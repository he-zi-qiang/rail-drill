package com.zwzl.system.oplog;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** 注册操作日志拦截器；order 大于鉴权拦截器（默认 0），保证 preHandle 在鉴权之后执行。登录接口也记录。 */
@Configuration
public class OperLogConfig implements WebMvcConfigurer {
    private final OperLogInterceptor interceptor;
    public OperLogConfig(OperLogInterceptor interceptor) { this.interceptor = interceptor; }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(interceptor).addPathPatterns("/api/**").excludePathPatterns("/api/ping").order(100);
    }
}

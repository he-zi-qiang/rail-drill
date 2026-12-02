package com.zwzl.ai;

/** 模型链全部失败（或故障开关打开），调用方应走业务降级 */
public class AiUnavailableException extends RuntimeException {
    public AiUnavailableException(String msg) { super(msg); }
}

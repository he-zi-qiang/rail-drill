package com.zwzl.common;

/** 统一返回结构 {code, msg, data}，code=0 表示成功 */
public record R<T>(int code, String msg, T data) {
    public static <T> R<T> ok(T data) { return new R<>(0, "ok", data); }
    public static <T> R<T> fail(ErrorCode e) { return new R<>(e.code(), e.msg(), null); }
    public static <T> R<T> fail(int code, String msg) { return new R<>(code, msg, null); }
}

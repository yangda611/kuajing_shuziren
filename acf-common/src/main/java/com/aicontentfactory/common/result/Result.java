package com.aicontentfactory.common.result;

import com.aicontentfactory.common.exception.ErrorCode;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 统一 API 返回体。
 * 所有 Controller 返回值都用此类包装，前端统一解析 code/message/data。
 * 为什么不用 Spring 的 ResponseEntity？——保持前端解析逻辑单一，
 * HTTP 状态码只用于网络层判断（200/401/500），业务状态用 code 字段区分。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Result<T> {

    /** 业务状态码，0 表示成功 */
    private int code;

    /** 提示信息 */
    private String message;

    /** 返回数据，无数据时为 null */
    private T data;

    /** 成功返回（无数据） */
    public static <T> Result<T> ok() {
        return new Result<>(0, "ok", null);
    }

    /** 成功返回（带数据） */
    public static <T> Result<T> ok(T data) {
        return new Result<>(0, "ok", data);
    }

    /** 成功返回（自定义消息） */
    public static <T> Result<T> ok(String message, T data) {
        return new Result<>(0, message, data);
    }

    /** 失败返回（使用 ErrorCode 的默认消息） */
    public static <T> Result<T> fail(ErrorCode errorCode) {
        return new Result<>(errorCode.getCode(), errorCode.getDefaultMessage(), null);
    }

    /** 失败返回（自定义消息，覆盖 ErrorCode 默认值） */
    public static <T> Result<T> fail(ErrorCode errorCode, String message) {
        return new Result<>(errorCode.getCode(), message, null);
    }

    /** 失败返回（完全自定义 code 和 message，仅用于极少数非标准场景） */
    public static <T> Result<T> fail(int code, String message) {
        return new Result<>(code, message, null);
    }
}

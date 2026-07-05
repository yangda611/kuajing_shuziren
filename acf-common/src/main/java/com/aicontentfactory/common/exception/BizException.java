package com.aicontentfactory.common.exception;

import lombok.Getter;

/**
 * 业务异常基类。
 * 携带 ErrorCode，全局异常处理器根据 ErrorCode 的 code 和 message 构建响应。
 * 为什么不直接用 RuntimeException？——需要在异常层统一携带错误码，
 * 让 Controller 和 ApplicationService 只需 throw 而不需要手动构建返回体。
 */
@Getter
public class BizException extends RuntimeException {

    private final ErrorCode errorCode;

    /**
     * @param errorCode 错误码枚举，默认消息从枚举取值
     */
    public BizException(ErrorCode errorCode) {
        super(errorCode.getDefaultMessage());
        this.errorCode = errorCode;
    }

    /**
     * @param errorCode    错误码枚举
     * @param customMessage 自定义消息，覆盖枚举中的默认值（用于需要动态拼接场景）
     */
    public BizException(ErrorCode errorCode, String customMessage) {
        super(customMessage);
        this.errorCode = errorCode;
    }
}

package com.aicontentfactory.common.exception;

import lombok.Getter;

/**
 * 统一错误码枚举。
 * 所有业务异常均通过此枚举定义错误码与默认提示文本，
 * 前端根据 code 做国际化或定制提示，message 作为兜底。
 */
@Getter
public enum ErrorCode {

    SYSTEM_ERROR(99999, "系统内部错误"),
    PARAM_INVALID(400, "参数校验失败"),
    UNAUTHORIZED(401, "未登录，请先登录"),
    FORBIDDEN(403, "无权限访问"),

    USER_NOT_FOUND(10001, "用户不存在"),
    USER_ALREADY_EXISTS(10002, "该手机号已注册"),

    MEMBERSHIP_EXPIRED(20001, "会员已过期，请续费后使用"),
    MEMBERSHIP_NOT_FOUND(20002, "会员记录不存在"),
    ORDER_NOT_FOUND(20003, "订单不存在"),
    ORDER_ALREADY_PAID(20004, "该订单已支付，请勿重复操作"),

    TASK_NOT_FOUND(30001, "任务不存在或已删除"),
    TASK_ALREADY_RUNNING(30002, "任务正在执行中，请勿重复触发"),

    MATERIAL_NOT_FOUND(40001, "素材不存在"),
    VOICE_PROFILE_NOT_FOUND(40002, "音色档案不存在"),
    AVATAR_PROFILE_NOT_FOUND(40003, "数字人形象不存在"),
    CONTENT_DRAFT_NOT_FOUND(40004, "内容草稿不存在"),
    COMPOSE_WORK_NOT_FOUND(40005, "合成作品不存在"),

    PUBLISH_ACCOUNT_NOT_BOUND(50001, "发布账号未绑定"),
    PUBLISH_FAILED(50002, "发布失败，请查看详情"),

    PAY_FAILED(60001, "支付失败"),
    PAY_CALLBACK_VERIFY_FAILED(60002, "支付回调验签失败");

    private final int code;
    private final String defaultMessage;

    ErrorCode(int code, String defaultMessage) {
        this.code = code;
        this.defaultMessage = defaultMessage;
    }
}

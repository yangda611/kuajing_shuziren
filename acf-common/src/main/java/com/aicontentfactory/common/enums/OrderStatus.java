package com.aicontentfactory.common.enums;

/**
 * 订单状态。
 * PENDING 待支付 → PAID 已支付 → REFUNDED 已退款 / CLOSED 已关闭（超时未支付）
 */
public enum OrderStatus {
    PENDING, PAID, CLOSED, REFUNDED
}

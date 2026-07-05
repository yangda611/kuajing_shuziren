package com.aicontentfactory.domain.membership.service;

import java.util.Map;

public interface PaymentProvider {
    /**
     * 创建支付订单并返回支付参数（如微信统一下单返回的 prepay_id）。
     * @return 支付平台交易号
     */
    String createOrder(PayRequest request);

    /**
     * 校验支付回调参数签名。
     * @return 校验通过时返回支付平台交易号，失败时返回 null
     */
    String verifyCallback(Map<String, String> params);
}

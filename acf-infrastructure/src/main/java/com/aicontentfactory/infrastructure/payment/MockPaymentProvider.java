package com.aicontentfactory.infrastructure.payment;

import com.aicontentfactory.domain.membership.service.PayRequest;
import com.aicontentfactory.domain.membership.service.PaymentProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.UUID;

@Slf4j
@Component
public class MockPaymentProvider implements PaymentProvider {

    @Override
    public String createOrder(PayRequest request) {
        return "MOCK_" + UUID.randomUUID().toString().replace("-", "").substring(0, 24);
    }

    @Override
    public String verifyCallback(Map<String, String> params) {
        String tradeNo = params.get("trade_no");
        if (tradeNo != null && tradeNo.startsWith("MOCK_")) {
            log.info("Mock支付回调验签通过: tradeNo={}", tradeNo);
            return tradeNo;
        }
        log.warn("Mock支付回调验签失败");
        return null;
    }
}

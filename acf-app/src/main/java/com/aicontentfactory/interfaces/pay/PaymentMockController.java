package com.aicontentfactory.interfaces.pay;

import com.aicontentfactory.application.membership.MembershipApplicationService;
import com.aicontentfactory.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Mock 支付回调接口。仅在 dev/test profile 下加载。
 * 前端或测试直接调用此接口模拟支付成功，无需真实拉起支付。
 */
@RestController
@RequestMapping("/api/pay/notify")
@Profile({"dev", "test"})
@RequiredArgsConstructor
public class PaymentMockController {

    private final MembershipApplicationService membershipApplicationService;

    @PostMapping("/mock")
    public Result<Void> mockPayCallback(@RequestBody Map<String, String> params) {
        String tradeNo = params.get("trade_no");
        membershipApplicationService.handlePaymentCallback(tradeNo, "MOCK");
        return Result.ok();
    }
}

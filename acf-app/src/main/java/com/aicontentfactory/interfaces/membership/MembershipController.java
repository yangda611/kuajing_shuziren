package com.aicontentfactory.interfaces.membership;

import com.aicontentfactory.application.membership.MembershipApplicationService;
import com.aicontentfactory.common.result.Result;
import com.aicontentfactory.domain.membership.model.Membership;
import com.aicontentfactory.domain.membership.model.MembershipOrder;
import com.aicontentfactory.interfaces.membership.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/membership")
@RequiredArgsConstructor
public class MembershipController {

    private final MembershipApplicationService membershipApplicationService;

    @GetMapping("/plans")
    public Result<List<PlanVO>> getPlans() {
        List<PlanVO> plans = membershipApplicationService.getPlans().stream()
                .map(PlanVO::from).toList();
        return Result.ok(plans);
    }

    @PostMapping("/orders")
    public Result<OrderVO> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long userId = (Long) auth.getPrincipal();
        MembershipOrder order = membershipApplicationService.createOrder(userId, request.getPlanCode());
        return Result.ok(OrderVO.from(order));
    }

    @GetMapping("/orders/{orderNo}")
    public Result<OrderVO> getOrder(@PathVariable String orderNo) {
        MembershipOrder order = membershipApplicationService.getOrder(orderNo);
        return Result.ok(OrderVO.from(order));
    }

    @GetMapping("/me")
    public Result<MembershipVO> getMyMembership() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        Long userId = (Long) auth.getPrincipal();
        Optional<Membership> membership = membershipApplicationService.getMembership(userId);
        return membership.map(m -> Result.ok(MembershipVO.from(m)))
                .orElse(Result.ok("暂无会员", null));
    }
}

package com.aicontentfactory.interfaces.admin;

import com.aicontentfactory.application.admin.AdminApplicationService;
import com.aicontentfactory.application.admin.dto.AdminDashboard;
import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.common.result.PageResult;
import com.aicontentfactory.common.result.Result;
import com.aicontentfactory.domain.membership.model.Membership;
import com.aicontentfactory.domain.membership.model.MembershipOrder;
import com.aicontentfactory.domain.membership.model.PromotionRule;
import com.aicontentfactory.domain.user.model.User;
import com.aicontentfactory.domain.user.model.UserRole;
import com.aicontentfactory.interfaces.admin.dto.AdjustMembershipRequest;
import com.aicontentfactory.interfaces.admin.dto.AdminOrderVO;
import com.aicontentfactory.interfaces.admin.dto.ChangeUserRoleRequest;
import com.aicontentfactory.interfaces.admin.dto.CreatePromotionRequest;
import com.aicontentfactory.interfaces.admin.dto.PromotionVO;
import com.aicontentfactory.interfaces.admin.dto.UserWithMembershipVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminApplicationService adminApplicationService;

    @GetMapping("/dashboard")
    public Result<AdminDashboard> dashboard() {
        return Result.ok(adminApplicationService.dashboard());
    }

    @GetMapping("/users")
    public Result<PageResult<UserWithMembershipVO>> listUsers(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String phone) {
        PageResult<User> pageResult = adminApplicationService.listUsers(page, size, phone);
        List<UserWithMembershipVO> vos = new ArrayList<>();
        for (User user : pageResult.getData()) {
            Membership membership = adminApplicationService.getUserMembership(user.getId()).orElse(null);
            vos.add(UserWithMembershipVO.from(user, membership));
        }
        PageResult<UserWithMembershipVO> result = new PageResult<>(
                pageResult.getTotal(), pageResult.getPageNo(), pageResult.getPageSize(), vos);
        return Result.ok(result);
    }

    @PostMapping("/users/{userId}/adjust-membership")
    public Result<Membership> adjustMembership(
            @PathVariable Long userId,
            @Valid @RequestBody AdjustMembershipRequest request) {
        Membership membership = adminApplicationService.adjustMembership(userId, request.getTotalMonths());
        return Result.ok(membership);
    }

    @PostMapping("/users/{userId}/role")
    public Result<UserWithMembershipVO> changeUserRole(
            @PathVariable Long userId,
            @Valid @RequestBody ChangeUserRoleRequest request) {
        User updated = adminApplicationService.changeUserRole(currentUserId(), userId, parseRole(request.getRole()));
        Membership membership = adminApplicationService.getUserMembership(updated.getId()).orElse(null);
        return Result.ok(UserWithMembershipVO.from(updated, membership));
    }

    @GetMapping("/orders")
    public Result<PageResult<AdminOrderVO>> listOrders(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String status) {
        PageResult<MembershipOrder> pageResult = adminApplicationService.listOrders(page, size, status);
        List<AdminOrderVO> vos = pageResult.getData().stream().map(AdminOrderVO::from).toList();
        PageResult<AdminOrderVO> result = new PageResult<>(
                pageResult.getTotal(), pageResult.getPageNo(), pageResult.getPageSize(), vos);
        return Result.ok(result);
    }

    @GetMapping("/promotions")
    public Result<List<PromotionVO>> listPromotions() {
        List<PromotionVO> vos = adminApplicationService.listPromotions().stream()
                .map(PromotionVO::from).toList();
        return Result.ok(vos);
    }

    @PostMapping("/promotions")
    public Result<PromotionVO> createPromotion(@Valid @RequestBody CreatePromotionRequest request) {
        PromotionRule rule = adminApplicationService.createPromotion(
                request.getCode(), request.getApplicablePlanCode(),
                request.getGiftMonths(), request.getValidFrom(),
                request.getValidTo(), request.getMaxUsesPerUser());
        return Result.ok(PromotionVO.from(rule));
    }

    @PostMapping("/promotions/{code}/disable")
    public Result<Void> disablePromotion(@PathVariable String code) {
        adminApplicationService.disablePromotion(code);
        return Result.ok();
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (Long) auth.getPrincipal();
    }

    private UserRole parseRole(String role) {
        try {
            return UserRole.valueOf(role.trim().toUpperCase());
        } catch (Exception e) {
            throw new BizException(ErrorCode.PARAM_INVALID, "不支持的角色: " + role);
        }
    }
}

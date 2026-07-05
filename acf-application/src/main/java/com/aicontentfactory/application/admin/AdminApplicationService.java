package com.aicontentfactory.application.admin;

import com.aicontentfactory.application.admin.dto.AdminDashboard;
import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.common.result.PageResult;
import com.aicontentfactory.domain.membership.model.Membership;
import com.aicontentfactory.domain.membership.model.MembershipOrder;
import com.aicontentfactory.domain.membership.model.PromotionRule;
import com.aicontentfactory.domain.membership.repository.MembershipOrderRepository;
import com.aicontentfactory.domain.membership.repository.MembershipRepository;
import com.aicontentfactory.domain.membership.repository.PromotionRuleRepository;
import com.aicontentfactory.domain.user.model.User;
import com.aicontentfactory.domain.user.model.UserRole;
import com.aicontentfactory.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminApplicationService {

    private static final String SUPER_ADMIN_PHONE = "15656561521";

    private final UserRepository userRepository;
    private final MembershipRepository membershipRepository;
    private final MembershipOrderRepository membershipOrderRepository;
    private final PromotionRuleRepository promotionRuleRepository;
    private final JdbcTemplate jdbcTemplate;

    public AdminDashboard dashboard() {
        LocalDateTime today = LocalDate.now().atStartOfDay();
        return AdminDashboard.builder()
                .totalUsers(count("SELECT COUNT(*) FROM t_user WHERE deleted = 0"))
                .adminUsers(count("SELECT COUNT(*) FROM t_user WHERE deleted = 0 AND role IN ('ADMIN','SUPER_ADMIN')"))
                .activeMembers(count("SELECT COUNT(*) FROM t_membership WHERE status = 1 AND expire_time > NOW()"))
                .paidOrdersToday(count("SELECT COUNT(*) FROM t_membership_order WHERE status = 'PAID' AND pay_time >= ?", today))
                .revenueToday(money("SELECT COALESCE(SUM(amount), 0) FROM t_membership_order WHERE status = 'PAID' AND pay_time >= ?", today))
                .contentDraftsToday(count("SELECT COUNT(*) FROM t_content_draft WHERE deleted = 0 AND create_time >= ?", today))
                .voiceSuccessToday(count("SELECT COUNT(*) FROM t_voice_clip WHERE status = 'SUCCESS' AND create_time >= ?", today))
                .avatarSuccessToday(count("SELECT COUNT(*) FROM t_avatar_clip WHERE status = 'SUCCESS' AND create_time >= ?", today))
                .publishSuccessToday(count("SELECT COUNT(*) FROM t_publish_task WHERE status = 'SUCCESS' AND create_time >= ?", today))
                .totalMaterials(count("SELECT COUNT(*) FROM t_material WHERE deleted = 0"))
                .publishAccounts(count("SELECT COUNT(*) FROM t_publish_account WHERE status = 'ACTIVE'"))
                .pendingTasks(count("SELECT COUNT(*) FROM t_task_job WHERE status IN ('PENDING','RETRYING')"))
                .failedTasks(count("SELECT COUNT(*) FROM t_task_job WHERE status IN ('FAILED','DEAD')"))
                .build();
    }

    public PageResult<User> listUsers(int page, int size, String phone) {
        long total = userRepository.countByPhoneLike(phone);
        int offset = (page - 1) * size;
        List<User> users = userRepository.findAll(offset, size, phone);
        return new PageResult<>(total, page, size, users);
    }

    public Optional<Membership> getUserMembership(Long userId) {
        return membershipRepository.findByUserId(userId);
    }

    @Transactional
    public Membership adjustMembership(Long userId, int totalMonths) {
        if (userRepository.findById(userId).isEmpty()) {
            throw new BizException(ErrorCode.USER_NOT_FOUND);
        }
        Membership membership = membershipRepository.findByUserId(userId)
                .orElseGet(() -> Membership.create(userId));
        membership.extend(totalMonths);
        membership = membershipRepository.save(membership);
        log.info("Admin adjusted membership: userId={}, totalMonths={}, expireTime={}",
                userId, totalMonths, membership.getExpireTime());
        return membership;
    }

    @Transactional
    public User changeUserRole(Long operatorUserId, Long targetUserId, UserRole role) {
        User operator = userRepository.findById(operatorUserId)
                .orElseThrow(() -> new BizException(ErrorCode.USER_NOT_FOUND));
        if (!operator.getRole().canManageAdmins()) {
            throw new BizException(ErrorCode.FORBIDDEN, "只有超级管理员可以分配管理员");
        }
        if (role == null || role == UserRole.SUPER_ADMIN) {
            throw new BizException(ErrorCode.PARAM_INVALID, "只能分配 USER 或 ADMIN 角色");
        }
        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new BizException(ErrorCode.USER_NOT_FOUND));
        if (target.getRole() == UserRole.SUPER_ADMIN || SUPER_ADMIN_PHONE.equals(target.getPhone())) {
            throw new BizException(ErrorCode.FORBIDDEN, "超级管理员账号不能被降级");
        }
        User updated = userRepository.save(target.withRole(role));
        log.info("Admin role changed: operatorUserId={}, targetUserId={}, role={}",
                operatorUserId, targetUserId, role);
        return updated;
    }

    public PageResult<MembershipOrder> listOrders(int page, int size, String status) {
        long total = membershipOrderRepository.countByStatus(status);
        int offset = (page - 1) * size;
        List<MembershipOrder> orders = membershipOrderRepository.findAll(offset, size, status);
        return new PageResult<>(total, page, size, orders);
    }

    public List<PromotionRule> listPromotions() {
        return promotionRuleRepository.findAll();
    }

    @Transactional
    public PromotionRule createPromotion(String code, String applicablePlanCode,
                                         int giftMonths, LocalDateTime validFrom,
                                         LocalDateTime validTo, int maxUsesPerUser) {
        if (promotionRuleRepository.findByCode(code).isPresent()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "活动编码已存在: " + code);
        }
        PromotionRule rule = new PromotionRule(null, code, applicablePlanCode,
                giftMonths, validFrom, validTo, maxUsesPerUser, true);
        rule = promotionRuleRepository.save(rule);
        log.info("Promotion created: code={}, applicablePlanCode={}, giftMonths={}",
                code, applicablePlanCode, giftMonths);
        return rule;
    }

    @Transactional
    public void disablePromotion(String code) {
        PromotionRule rule = promotionRuleRepository.findByCode(code)
                .orElseThrow(() -> new BizException(ErrorCode.PARAM_INVALID, "活动不存在: " + code));
        PromotionRule disabled = new PromotionRule(rule.getId(), rule.getCode(),
                rule.getApplicablePlanCode(), rule.getGiftMonths(),
                rule.getValidFrom(), rule.getValidTo(),
                rule.getMaxUsesPerUser(), false);
        promotionRuleRepository.save(disabled);
        log.info("Promotion disabled: code={}", code);
    }

    private long count(String sql, Object... args) {
        Long value = jdbcTemplate.queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
    }

    private BigDecimal money(String sql, Object... args) {
        BigDecimal value = jdbcTemplate.queryForObject(sql, BigDecimal.class, args);
        return value == null ? BigDecimal.ZERO : value;
    }
}

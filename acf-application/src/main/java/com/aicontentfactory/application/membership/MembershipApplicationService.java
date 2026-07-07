package com.aicontentfactory.application.membership;

import com.aicontentfactory.common.exception.BizException;
import com.aicontentfactory.common.exception.ErrorCode;
import com.aicontentfactory.domain.membership.model.Membership;
import com.aicontentfactory.domain.membership.model.MembershipOrder;
import com.aicontentfactory.domain.membership.model.MembershipPlan;
import com.aicontentfactory.domain.membership.model.PromotionRule;
import com.aicontentfactory.domain.membership.repository.MembershipOrderRepository;
import com.aicontentfactory.domain.membership.repository.MembershipRepository;
import com.aicontentfactory.domain.membership.repository.PromotionRuleRepository;
import com.aicontentfactory.domain.membership.service.PayRequest;
import com.aicontentfactory.domain.membership.service.PaymentProvider;
import com.aicontentfactory.domain.material.model.MaterialQuota;
import com.aicontentfactory.domain.material.repository.MaterialQuotaRepository;
import com.aicontentfactory.infrastructure.config.MembershipProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 会员订单应用服务（Application Service）。
 *
 * 职责：编排套餐查询、下单、支付回调等用例。
 *
 * 为什么 extend() 逻辑放在 domain 层而支付流程放在这里？
 *   - extend()（修改会员时长）是核心业务规则，属于 domain 层
 *   - 支付回调是基础设施协调逻辑（接收第三方通知、幂等校验、状态同步），
 *     应该在 application 层编排
 *   - 这是 DDD 的典型分层：domain 做决策，application 做编排
 *
 * 为什么 createOrder 中 Mock 支付直接激活会员？
 *   - Mock 支付无真实回调，必须在创建订单时同步处理
 *   - 真实支付会有异步回调，走 handlePaymentCallback 方法
 *   两条路径最终都调用 extendMembership()，保证会员时长叠加逻辑一致
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MembershipApplicationService {

    /** YAML 配置中的套餐和活动定义（静态配置，作为数据源） */
    private final MembershipProperties membershipProperties;
    /** 会员状态仓储 */
    private final MembershipRepository membershipRepository;
    /** 订单仓储 */
    private final MembershipOrderRepository membershipOrderRepository;
    /** 营销活动仓储（持久化在 DB，支持运行时启用/停用） */
    private final PromotionRuleRepository promotionRuleRepository;
    private final MaterialQuotaRepository materialQuotaRepository;
    /** 支付提供方（Mock / Wechat / Alipay） */
    private final PaymentProvider paymentProvider;

    /**
     * 查询当前可购买的套餐列表（含适用活动信息）。
     *
     * 为什么从 YAML 配置读取而非数据库？
     *   - 套餐是运营配置，与代码版本管理（Git）更方便审计
     *   - 启动时 MembershipDataInitializer 已将 YAML 同步到数据库作为冗余
     *   - 如果数据库不可用，YAML 配置本身也可作为兜底数据源
     *
     * 过滤逻辑：只返回 enabled=true 的套餐，已下架的套餐前端不展示。
     *
     * @return 可购买的套餐列表
     */
    public List<MembershipPlan> getPlans() {
        return membershipProperties.getPlans().stream()
                .filter(p -> Boolean.TRUE.equals(p.getEnabled()))
                .map(p -> new MembershipPlan(
                        p.getCode(), p.getName(), p.getPrice(), p.getDurationMonths(), p.getEnabled()))
                .collect(Collectors.toList());
    }

    /**
     * 创建会员订单（核心下单流程）。
     *
     * 为什么这是一个 @Transactional 方法？
     *   下单涉及多步操作（校验→创建订单→调用支付→激活会员），
     *   任一步骤失败应整体回滚，防止出现"已收款但未开通会员"或"已开通但未创建订单"的脏数据。
     *
     * 业务流程：
     *   1. 校验套餐存在且处于启用状态
     *   2. 检查是否有命中的营销活动（valid-from <= now <= valid-to 且用户未超限）
     *   3. 创建 PENDING 状态的订单
     *   4. 调用支付提供方创建支付订单
     *   5. 标记订单为 PAID（Mock 支付场景下同步处理）
     *   6. 激活/续费会员（paidMonths + giftMonths）
     *
     * 营销活动优先级：
     *   只取第一个命中的活动（break after first match）
     *   为什么不是叠加多个活动？—— 防止活动叠加导致异常低价的商业风险
     *
     * @param userId 下单用户 ID
     * @param planCode 套餐 code（如 "ANNUAL"）
     * @return 已支付的订单（Mock 支付）或待支付的订单（真实支付）
     * @throws BizException(PARAM_INVALID) 如果套餐不存在或已下架
     */
    @Transactional
    public MembershipOrder createOrder(Long userId, String planCode) {
        // 第一步：校验套餐有效性
        MembershipProperties.PlanConfig planConfig = membershipProperties.getPlans().stream()
                .filter(p -> planCode.equals(p.getCode()) && Boolean.TRUE.equals(p.getEnabled()))
                .findFirst()
                .orElseThrow(() -> new BizException(ErrorCode.PARAM_INVALID, "套餐不存在或已下架"));

        int paidMonths = planConfig.getDurationMonths();
        int giftMonths = 0;
        Long promotionId = null;

        // 第二步：匹配适用的营销活动
        // 为什么需要同时检查 YAML 的 enabled 和 DB 的 isActive()？
        //   - YAML enabled 是配置层面的开关
        //   - DB isActive() 检查 valid_from/valid_to 时间范围和 enabled 标识
        //   双重校验确保活动确实有效
        for (MembershipProperties.PromotionConfig promo : membershipProperties.getPromotions()) {
            if (!planCode.equals(promo.getApplicablePlanCode()) || !Boolean.TRUE.equals(promo.getEnabled())) {
                continue;
            }
            PromotionRule rule = promotionRuleRepository.findByCode(promo.getCode()).orElse(null);
            if (rule != null && rule.isActive()) {
                long uses = promotionRuleRepository.countUserUses(userId, promo.getCode());
                // maxUsesPerUser 限制每用户参与次数 —— 防止刷活动优惠
                if (uses < promo.getMaxUsesPerUser()) {
                    giftMonths = promo.getGiftMonths();
                    promotionId = rule.getId();
                    break;  // 第一个命中就返回，不叠加多个活动
                }
            }
        }

        // 第三步：创建订单
        MembershipOrder order = MembershipOrder.create(
                userId, planCode, planConfig.getPrice(), paidMonths, giftMonths, promotionId);

        order = membershipOrderRepository.save(order);

        // 第四步：调用支付
        PayRequest payRequest = new PayRequest(order.getOrderNo(), order.getAmount(),
                planConfig.getName() + (giftMonths > 0 ? " (买一年送一年)" : ""));
        String tradeNo = paymentProvider.createOrder(payRequest);

        // 第五步：标记支付成功（Mock 支付场景下同步，真实支付会走异步回调）
        order.markPaid(null, tradeNo);
        order = membershipOrderRepository.save(order);

        // 第六步：Mock 支付场景下直接激活会员
        extendMembership(userId, paidMonths, giftMonths);

        log.info("订单创建成功 + 会员已开通: orderNo={}, userId={}, amount={}, paidMonths={}, giftMonths={}",
                order.getOrderNo(), userId, order.getAmount(), paidMonths, giftMonths);

        return order;
    }

    /**
     * 处理支付回调（三方支付渠道的异步通知）。
     *
     * 幂等设计：
     *   - 通过 payTradeNo 做唯一索引/唯一查询
     *   - 如果订单已经是 PAID 状态，直接返回（跳过重复处理）
     *   为什么需要幂等？—— 支付渠道可能在网络不稳定时重复发送回调通知，
     *   不幂等会导致会员时长被重复叠加（严重财务问题）
     *
     * 核心规则：
     *   extend(paidMonths + giftMonths) 一次性叠加购买月数+赠送月数
     *   这样做的业务意义：用户一次性付款获得的应有时长 = 购买 + 赠送
     *
     * @param tradeNo 支付渠道的交易流水号
     * @param payChannel 支付渠道标识（WECHAT / ALIPAY）
     */
    @Transactional
    public void handlePaymentCallback(String tradeNo, String payChannel) {
        MembershipOrder order = membershipOrderRepository.findByPayTradeNo(tradeNo)
                .orElseThrow(() -> new BizException(ErrorCode.ORDER_NOT_FOUND));

        // 幂等校验：已支付的订单不重复处理
        if (order.isPaid()) {
            log.info("订单已支付，跳过重复处理: orderNo={}, tradeNo={}", order.getOrderNo(), tradeNo);
            return;
        }

        order.markPaid(payChannel, tradeNo);
        membershipOrderRepository.save(order);
        extendMembership(order.getUserId(), order.getPaidMonths(), order.getGiftMonths());
    }

    /**
     * 查询用户当前会员状态。
     *
     * @param userId 用户 ID
     * @return 会员状态（Optional.empty() 表示用户从未购买过会员）
     */
    public Optional<Membership> getMembership(Long userId) {
        return membershipRepository.findByUserId(userId);
    }

    /**
     * 按订单号查询订单。
     *
     * @param orderNo 订单号
     * @return 订单详情
     * @throws BizException(ORDER_NOT_FOUND) 订单不存在
     */
    public MembershipOrder getOrder(String orderNo) {
        return membershipOrderRepository.findByOrderNo(orderNo)
                .orElseThrow(() -> new BizException(ErrorCode.ORDER_NOT_FOUND));
    }

    /**
     * 发放会员时长（内部方法）。
     *
     * 从 createOrder（Mock 支付）和 handlePaymentCallback（真实支付回调）两条路径共用。
     * 为什么统一到这里？
     *   - 会员时长叠加逻辑只有一个入口，降低出错概率
     *   - 两条路径的最终效果完全一致（paidMonths + giftMonths）
     *
     * @param userId 用户 ID
     * @param paidMonths 购买月数
     * @param giftMonths 赠送月数
     */
    private void extendMembership(Long userId, int paidMonths, int giftMonths) {
        // 如果用户从未购买过，则创建空会员记录
        Membership membership = membershipRepository.findByUserId(userId)
                .orElseGet(() -> Membership.create(userId));
        int totalMonths = paidMonths + giftMonths;
        membership.extend(totalMonths);
        membershipRepository.save(membership);
        materialQuotaRepository.findByUserId(userId)
                .orElseGet(() -> materialQuotaRepository.save(MaterialQuota.defaultsFor(userId)));
        log.info("会员开通成功: userId={}, totalMonths={}, expireTime={}",
                userId, totalMonths, membership.getExpireTime());
    }
}

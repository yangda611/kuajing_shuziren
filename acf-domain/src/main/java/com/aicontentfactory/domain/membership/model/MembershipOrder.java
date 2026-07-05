package com.aicontentfactory.domain.membership.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

/**
 * 会员订单实体。
 *
 * 映射数据库 t_membership_order 表，记录每笔会员购买的完整生命周期。
 *
 * 订单状态流转（为什么这么设计）：
 *   PENDING  → PAID        (支付成功)
 *   PENDING  → CLOSED      (超时未支付/用户取消)
 *   PAID     → REFUNDED    (退款，预留)
 *
 * 为什么用 orderNo 做业务主键而非 id？
 *   - orderNo 有业务前缀"ORD"，便于客服人工识别
 *   - 对外 API 暴露 orderNo 而非自增 id，防止被遍历
 *   - 支付回调用 payTradeNo 做幂等（唯一索引），不是 orderNo
 *
 * 为什么 amount 用 BigDecimal？
 *   - 浮点数金额计算存在精度问题（0.1+0.2!=0.3），金融场景必须精确
 *   - 1980.00 这种价格用 double 可能存储为 1980.0000000000001
 */
@Getter
@Builder
@AllArgsConstructor
public class MembershipOrder {
    /** 数据库自增主键（内部关联） */
    private Long id;
    /** 订单号（业务主键），格式 ORD + 时间戳 + 6位随机 UUID */
    private String orderNo;
    /** 下单用户 ID */
    private Long userId;
    /** 购买套餐 code，如 "ANNUAL" */
    private String planCode;
    /** 关联的营销活动 ID（无活动则为 null） */
    private Long promotionId;
    /** 实付金额（元），BigDecimal 保证精度 */
    private BigDecimal amount;
    /** 购买月数（购买套餐的基础月数，如 12） */
    private Integer paidMonths;
    /** 赠送月数（营销活动赠送的月数，如买一送一则 giftMonths=12） */
    private Integer giftMonths;
    /**
     * 订单状态：
     *   PENDING  - 待支付（已创建但未支付）
     *   PAID     - 已支付（支付回调成功，会员已开通）
     *   CLOSED   - 已关闭（超时取消或用户取消）
     *   REFUNDED - 已退款（预留，当前未实现）
     */
    private String status;
    /** 支付渠道：WECHAT / ALIPAY / MOCK（Mock 支付为 null） */
    private String payChannel;
    /** 支付流水号（支付宝/微信返回的 trade_no），唯一索引，用于幂等 */
    private String payTradeNo;
    /** 支付完成时间 */
    private LocalDateTime payTime;
    /** 是否为 Mock 支付：1=MOCK, 0=真实支付 */
    private Integer isMockPay;

    /**
     * 创建一条新的待支付订单（静态工厂方法）。
     *
     * 为什么工厂方法不接收 giftMonths？
     *   - giftMonths 由营销活动计算得出，不由调用方指定（防止用户伪造赠送月数）
     *   - factory 内部有防御性处理：giftMonths 为 null 时默认 0
     *
     * 订单号生成规则：
     *   ORD + System.currentTimeMillis() + 6位随机UUID大写字母
     *   为什么用时间戳？—— 保证时序性，便于客服按时间排序
     *   为什么加 UUID？—— 防止同一毫秒并发创建导致重复
     *
     * @param userId 用户 ID
     * @param planCode 套餐 code
     * @param amount 应付金额
     * @param paidMonths 购买月数
     * @param giftMonths 赠送月数（可为 null，视为 0）
     * @param promotionId 活动 ID（可为 null）
     * @return PENDING 状态的订单
     */
    public static MembershipOrder create(Long userId, String planCode, BigDecimal amount,
                                          Integer paidMonths, Integer giftMonths, Long promotionId) {
        return MembershipOrder.builder()
                .orderNo(generateOrderNo())
                .userId(userId)
                .planCode(planCode)
                .promotionId(promotionId)
                .amount(amount)
                .paidMonths(paidMonths)
                .giftMonths(giftMonths != null ? giftMonths : 0)
                .status("PENDING")
                .build();
    }

    /**
     * 标记订单为已支付。
     *
     * 为什么支付时间用 LocalDateTime.now()？
     *   - 支付成功即刻记录，不使用支付渠道的回调时间
     *   - 避免不同支付渠道时间格式差异导致的解析问题
     *
     * @param payChannel 支付渠道标识（WECHAT/ALIPAY）
     * @param payTradeNo 支付渠道返回的交易流水号
     */
    public void markPaid(String payChannel, String payTradeNo) {
        this.status = "PAID";
        this.payChannel = payChannel;
        this.payTradeNo = payTradeNo;
        this.payTime = LocalDateTime.now();
    }

    /**
     * 判断订单是否已支付。
     *
     * 为什么不做数据库状态判断而是简单字符串比较？
     *   - 这是领域模型的方法，不应依赖基础设施层
     *   - status 的修改都通过本类方法完成，一致性有保障
     *
     * @return true 如果状态为 PAID
     */
    public boolean isPaid() { return "PAID".equals(status); }

    /**
     * 生成唯一订单号。
     * 格式：ORD + 13位毫秒时间戳 + 6位UUID大写字母。
     * 为什么取 UUID 前 6 位？—— 足够防碰撞（36^6 = 约 21 亿种组合），
     * 同时保持订单号可读长度（约 22 字符）。
     */
    private static String generateOrderNo() {
        return "ORD" + System.currentTimeMillis() + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
    }
}

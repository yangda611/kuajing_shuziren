package com.aicontentfactory.domain.membership.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import java.time.LocalDateTime;

/**
 * 会员状态聚合根（Aggregate Root）。
 *
 * 映射数据库 t_membership 表，每个用户最多有一条记录。
 * 核心业务规则：会员时长的叠加逻辑在 extend() 方法中。
 *
 * 为什么是"聚合根"而非普通实体？
 *   - 会员状态在业务中充当"合同"角色：expireTime 决定用户是否有权使用付费功能
 *   - 所有对 expireTime 的修改必须通过本类的 extend() 方法，
 *     外部代码不能直接 setExpireTime()，保证业务规则的内聚
 */
@Getter
@AllArgsConstructor
public class Membership {
    /** 数据库自增主键 */
    private Long id;
    /** 关联用户 ID（唯一索引），一对一关系 */
    private Long userId;
    /** 会员到期时间。null 表示从未开通；过去的时间表示已过期 */
    private LocalDateTime expireTime;
    /**
     * 会员状态：0=非会员/已过期, 1=有效会员。
     * 为什么不用 Boolean？
     *   - 0/1 与数据库 TINYINT 直接对应，无需转换
     *   - 预留扩展：未来可增加 2=冻结, 3=已退款
     */
    private Integer status;

    /**
     * 为新用户创建空的会员记录。
     *
     * 什么时候调用？—— 首次购买时（MembershipApplicationService.extendMembership）
     * 为什么新用户需要"空记录"？—— extend() 方法对 null expireTime 有特殊处理：
     * 从"现在"开始计算，与"续费"（在已有基础上叠加）区分开。
     *
     * @param userId 用户 ID
     * @return 初始状态的 Membership，expireTime=null，status=0
     */
    public static Membership create(Long userId) {
        return new Membership(null, userId, null, 0);
    }

    /**
     * 判断用户当前是否为有效会员。
     *
     * 为什么需要两个条件？
     *   - expireTime != null：从未开通的会员记录 expireTime 为 null
     *   - expireTime.isAfter(now)：到期时间必须在未来
     *   - status == 1：被冻结/退款的会员即使 expireTime 未到也不应享有权益
     *
     * @return true 如果会员在当前时刻有效
     */
    public boolean isActive() {
        return expireTime != null && expireTime.isAfter(LocalDateTime.now()) && status == 1;
    }

    /**
     * 增加会员有效时长（核心业务逻辑）。
     *
     * 叠加规则（为什么这么设计）：
     *   情况 1：当前是有效会员（expireTime 在未来）→ 在原到期时间上叠加
     *          —— 公平定价：用户续费不应该"浪费"已有的剩余会员时长
     *          例如：用户 12 月 1 日到期，11 月续费一年 → 新到期日 = 12 月 1 日 + 12 个月
     *   情况 2：已过期或从未开通 → 从"现在"开始叠加
     *          —— 过期后重新购买按新购买时间算，不允许"补回"过期时间段
     *
     * 为什么从 now() 取时间而非传参数？
     *   - 避免调用方传错时间（时区问题、业务作弊等）
     *   - 服务器时间单一可信源，保证一致性
     *
     * 为什么同时设置 status = 1？
     *   - extend 的语义就是"开通/续费"，开通后自然应标记为有效
     *
     * @param totalMonths 增加的月数（购买月数 + 赠送月数）
     */
    public void extend(int totalMonths) {
        // 如果当前是有效会员，在到期时间上叠加；否则从此刻开始
        LocalDateTime base = (expireTime != null && expireTime.isAfter(LocalDateTime.now()))
                ? expireTime : LocalDateTime.now();
        this.expireTime = base.plusMonths(totalMonths);
        this.status = 1;
    }
}

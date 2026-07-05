package com.aicontentfactory.domain.membership.repository;

import com.aicontentfactory.domain.membership.model.MembershipOrder;

import java.util.List;
import java.util.Optional;

public interface MembershipOrderRepository {
    Optional<MembershipOrder> findByOrderNo(String orderNo);
    Optional<MembershipOrder> findByPayTradeNo(String tradeNo);
    MembershipOrder save(MembershipOrder order);

    /** 按状态查询订单总数（status可为null表示不过滤） */
    long countByStatus(String status);
    /** 分页查询订单 */
    List<MembershipOrder> findAll(int offset, int limit, String status);
    /** 按用户ID查询订单列表 */
    List<MembershipOrder> findByUserId(Long userId);
}

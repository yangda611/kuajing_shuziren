package com.aicontentfactory.infrastructure.repository;

import com.aicontentfactory.domain.membership.model.MembershipOrder;
import com.aicontentfactory.domain.membership.repository.MembershipOrderRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class MembershipOrderRepositoryImpl implements MembershipOrderRepository {

    private final MembershipOrderMapper membershipOrderMapper;
    private final JdbcTemplate jdbcTemplate;

    @Override
    public Optional<MembershipOrder> findByOrderNo(String orderNo) {
        MembershipOrderDO o = membershipOrderMapper.selectOne(
                new LambdaQueryWrapper<MembershipOrderDO>().eq(MembershipOrderDO::getOrderNo, orderNo));
        return Optional.ofNullable(o).map(this::toDomain);
    }

    @Override
    public Optional<MembershipOrder> findByPayTradeNo(String tradeNo) {
        MembershipOrderDO o = membershipOrderMapper.selectOne(
                new LambdaQueryWrapper<MembershipOrderDO>().eq(MembershipOrderDO::getPayTradeNo, tradeNo));
        return Optional.ofNullable(o).map(this::toDomain);
    }

    @Override
    public MembershipOrder save(MembershipOrder order) {
        MembershipOrderDO o = toDO(order);
        if (order.getId() == null) {
            membershipOrderMapper.insert(o);
        } else {
            membershipOrderMapper.updateById(o);
        }
        return toDomain(o);
    }

    @Override
    public long countByStatus(String status) {
        LambdaQueryWrapper<MembershipOrderDO> wrapper = new LambdaQueryWrapper<>();
        if (status != null && !status.isEmpty()) {
            wrapper.eq(MembershipOrderDO::getStatus, status);
        }
        return membershipOrderMapper.selectCount(wrapper);
    }

    @Override
    public List<MembershipOrder> findAll(int offset, int limit, String status) {
        LambdaQueryWrapper<MembershipOrderDO> wrapper = new LambdaQueryWrapper<>();
        if (status != null && !status.isEmpty()) {
            wrapper.eq(MembershipOrderDO::getStatus, status);
        }
        wrapper.orderByDesc(MembershipOrderDO::getId).last("LIMIT " + offset + "," + limit);
        return membershipOrderMapper.selectList(wrapper).stream().map(this::toDomain).toList();
    }

    @Override
    public List<MembershipOrder> findByUserId(Long userId) {
        return membershipOrderMapper.selectList(
                new LambdaQueryWrapper<MembershipOrderDO>().eq(MembershipOrderDO::getUserId, userId))
                .stream().map(this::toDomain).toList();
    }

    private MembershipOrder toDomain(MembershipOrderDO o) {
        return MembershipOrder.builder()
                .id(o.getId()).orderNo(o.getOrderNo()).userId(o.getUserId())
                .planCode(null) // reconstructed from planId in application layer if needed
                .promotionId(o.getPromotionId()).amount(o.getAmount())
                .paidMonths(o.getPaidMonths()).giftMonths(o.getGiftMonths())
                .status(o.getStatus()).payChannel(o.getPayChannel())
                .payTradeNo(o.getPayTradeNo()).payTime(o.getPayTime())
                .isMockPay(o.getIsMockPay()).build();
    }

    private MembershipOrderDO toDO(MembershipOrder order) {
        MembershipOrderDO o = new MembershipOrderDO();
        o.setId(order.getId());
        o.setOrderNo(order.getOrderNo());
        o.setUserId(order.getUserId());
        // 根据 planCode 查找 planId，因为 DDL 用 plan_id 而非 plan_code
        if (order.getPlanCode() != null) {
            Long planId = lookupPlanId(order.getPlanCode());
            o.setPlanId(planId);
        }
        o.setAmount(order.getAmount());
        o.setPaidMonths(order.getPaidMonths());
        o.setGiftMonths(order.getGiftMonths());
        o.setStatus(order.getStatus());
        o.setPayChannel(order.getPayChannel());
        o.setPayTradeNo(order.getPayTradeNo());
        o.setPayTime(order.getPayTime());
        o.setIsMockPay(order.getIsMockPay());
        o.setPromotionId(order.getPromotionId());
        return o;
    }

    private Long lookupPlanId(String planCode) {
        return jdbcTemplate.queryForObject(
                "SELECT id FROM t_membership_plan WHERE code = ?", Long.class, planCode);
    }
}

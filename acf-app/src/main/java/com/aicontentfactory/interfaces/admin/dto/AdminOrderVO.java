package com.aicontentfactory.interfaces.admin.dto;

import com.aicontentfactory.domain.membership.model.MembershipOrder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class AdminOrderVO {
    private Long id;
    private String orderNo;
    private Long userId;
    private String planCode;
    private Long promotionId;
    private BigDecimal amount;
    private Integer paidMonths;
    private Integer giftMonths;
    private String status;
    private String payChannel;
    private String payTradeNo;
    private LocalDateTime payTime;
    private Integer isMockPay;

    public static AdminOrderVO from(MembershipOrder order) {
        AdminOrderVO vo = new AdminOrderVO();
        vo.setId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setUserId(order.getUserId());
        vo.setPlanCode(order.getPlanCode());
        vo.setPromotionId(order.getPromotionId());
        vo.setAmount(order.getAmount());
        vo.setPaidMonths(order.getPaidMonths());
        vo.setGiftMonths(order.getGiftMonths());
        vo.setStatus(order.getStatus());
        vo.setPayChannel(order.getPayChannel());
        vo.setPayTradeNo(order.getPayTradeNo());
        vo.setPayTime(order.getPayTime());
        vo.setIsMockPay(order.getIsMockPay());
        return vo;
    }
}

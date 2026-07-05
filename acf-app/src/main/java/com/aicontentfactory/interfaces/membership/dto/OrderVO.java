package com.aicontentfactory.interfaces.membership.dto;

import com.aicontentfactory.domain.membership.model.MembershipOrder;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class OrderVO {
    private String orderNo;
    private String planCode;
    private BigDecimal amount;
    private Integer paidMonths;
    private Integer giftMonths;
    private String status;
    private String payChannel;
    private String payTradeNo;

    public static OrderVO from(MembershipOrder order) {
        OrderVO vo = new OrderVO();
        vo.setOrderNo(order.getOrderNo());
        vo.setPlanCode(order.getPlanCode());
        vo.setAmount(order.getAmount());
        vo.setPaidMonths(order.getPaidMonths());
        vo.setGiftMonths(order.getGiftMonths());
        vo.setStatus(order.getStatus());
        vo.setPayChannel(order.getPayChannel());
        vo.setPayTradeNo(order.getPayTradeNo());
        return vo;
    }
}

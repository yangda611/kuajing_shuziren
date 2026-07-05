package com.aicontentfactory.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_membership_order")
public class MembershipOrderDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String orderNo;
    private Long userId;
    private Long planId;
    private Long promotionId;
    private BigDecimal amount;
    private Integer paidMonths;
    private Integer giftMonths;
    private String status;
    private String payChannel;
    private String payTradeNo;
    private LocalDateTime payTime;
    private Integer isMockPay;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

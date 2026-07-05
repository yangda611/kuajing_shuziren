package com.aicontentfactory.infrastructure.repository;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("t_promotion_rule")
public class PromotionRuleDO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String applicablePlanCode;
    private Integer giftMonths;
    private LocalDateTime validFrom;
    private LocalDateTime validTo;
    private Integer maxUsesPerUser;
    private Integer enabled;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}

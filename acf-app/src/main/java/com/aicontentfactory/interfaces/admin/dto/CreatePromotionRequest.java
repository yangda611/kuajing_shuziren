package com.aicontentfactory.interfaces.admin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CreatePromotionRequest {
    @NotBlank(message = "活动编码不能为空")
    private String code;
    @NotBlank(message = "适用套餐编码不能为空")
    private String applicablePlanCode;
    @NotNull(message = "赠送月数不能为空")
    private Integer giftMonths;
    @NotNull(message = "开始时间不能为空")
    private LocalDateTime validFrom;
    @NotNull(message = "结束时间不能为空")
    private LocalDateTime validTo;
    private Integer maxUsesPerUser = 1;
}

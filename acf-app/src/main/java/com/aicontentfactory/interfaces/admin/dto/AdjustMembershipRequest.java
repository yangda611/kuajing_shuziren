package com.aicontentfactory.interfaces.admin.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class AdjustMembershipRequest {
    @NotNull(message = "会员月数不能为空")
    @Positive(message = "会员月数必须大于0")
    private Integer totalMonths;
}

package com.aicontentfactory.interfaces.membership.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class CreateOrderRequest {
    @NotBlank(message = "套餐编码不能为空")
    private String planCode;
}

package com.aicontentfactory.domain.membership.service;

import lombok.AllArgsConstructor;
import lombok.Data;
import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class PayRequest {
    private String orderNo;
    private BigDecimal amount;
    private String description;
}

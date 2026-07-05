package com.aicontentfactory.domain.membership.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class MembershipPlan {
    private String code;
    private String name;
    private BigDecimal price;
    private Integer durationMonths;
    private Boolean enabled;
}

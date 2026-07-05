package com.aicontentfactory.interfaces.membership.dto;

import com.aicontentfactory.domain.membership.model.MembershipPlan;
import lombok.Data;
import java.math.BigDecimal;

@Data
public class PlanVO {
    private String code;
    private String name;
    private BigDecimal price;
    private Integer durationMonths;

    public static PlanVO from(MembershipPlan plan) {
        PlanVO vo = new PlanVO();
        vo.setCode(plan.getCode());
        vo.setName(plan.getName());
        vo.setPrice(plan.getPrice());
        vo.setDurationMonths(plan.getDurationMonths());
        return vo;
    }
}

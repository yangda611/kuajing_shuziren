package com.aicontentfactory.interfaces.admin.dto;

import com.aicontentfactory.domain.membership.model.PromotionRule;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PromotionVO {
    private Long id;
    private String code;
    private String applicablePlanCode;
    private Integer giftMonths;
    private LocalDateTime validFrom;
    private LocalDateTime validTo;
    private Integer maxUsesPerUser;
    private Boolean enabled;

    public static PromotionVO from(PromotionRule rule) {
        PromotionVO vo = new PromotionVO();
        vo.setId(rule.getId());
        vo.setCode(rule.getCode());
        vo.setApplicablePlanCode(rule.getApplicablePlanCode());
        vo.setGiftMonths(rule.getGiftMonths());
        vo.setValidFrom(rule.getValidFrom());
        vo.setValidTo(rule.getValidTo());
        vo.setMaxUsesPerUser(rule.getMaxUsesPerUser());
        vo.setEnabled(rule.getEnabled());
        return vo;
    }
}

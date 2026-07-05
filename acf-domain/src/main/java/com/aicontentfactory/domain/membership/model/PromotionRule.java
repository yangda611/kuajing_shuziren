package com.aicontentfactory.domain.membership.model;

import lombok.AllArgsConstructor;
import lombok.Getter;
import java.time.LocalDateTime;

@Getter
@AllArgsConstructor
public class PromotionRule {
    private Long id;
    private String code;
    private String applicablePlanCode;
    private Integer giftMonths;
    private LocalDateTime validFrom;
    private LocalDateTime validTo;
    private Integer maxUsesPerUser;
    private Boolean enabled;

    public boolean isActive() {
        LocalDateTime now = LocalDateTime.now();
        return Boolean.TRUE.equals(enabled)
                && validFrom != null && !validFrom.isAfter(now)
                && validTo != null && !validTo.isBefore(now);
    }
}

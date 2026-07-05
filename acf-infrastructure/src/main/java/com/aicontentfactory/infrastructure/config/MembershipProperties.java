package com.aicontentfactory.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 会员套餐与活动配置读取。
 * 从 application.yml 的 membership 段映射，启动时由 MembershipDataInitializer 同步到数据库。
 * 为什么不直接读数据库？——套餐和活动是运营配置，改配置文件 + 重启 比改数据库 + 后台操作更简洁可控。
 */
@Data
@Component
@ConfigurationProperties(prefix = "membership")
public class MembershipProperties {

    private List<PlanConfig> plans = new ArrayList<>();
    private List<PromotionConfig> promotions = new ArrayList<>();

    @Data
    public static class PlanConfig {
        /** 套餐唯一标识，程序内用此值关联，不自增ID */
        private String code;
        private String name;
        private BigDecimal price;
        private Integer durationMonths;
        private Boolean enabled;
    }

    @Data
    public static class PromotionConfig {
        /** 活动编码 */
        private String code;
        /** 适用套餐code */
        private String applicablePlanCode;
        private Integer giftMonths;
        private LocalDateTime validFrom;
        private LocalDateTime validTo;
        private Integer maxUsesPerUser;
        private Boolean enabled;
    }
}

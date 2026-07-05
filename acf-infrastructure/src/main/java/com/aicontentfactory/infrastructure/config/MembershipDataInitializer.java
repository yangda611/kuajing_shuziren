package com.aicontentfactory.infrastructure.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 应用启动时同步套餐和营销活动配置到数据库。
 *
 * 设计动机：
 *   为什么不在 SQL init 脚本中写死套餐数据？
 *     1. 套餐价格是运营配置，频繁修改，不适合放在 SQL 迁移脚本中
 *     2. application.yml 是代码的一部分，与 Git 版本管理结合更好
 *        —— 每次价格调整都有 Git commit 记录、Code Review、审计追踪
 *     3. 改 YAML + 重启 = 套餐更新生效，不需要手动执行 SQL
 *
 * Upsert 策略（INSERT ... ON DUPLICATE KEY UPDATE）：
 *   - 按 code 做唯一索引匹配
 *   - 存在则更新价格/时长/状态（运营改了 YAML 后重启自动同步）
 *   - 不存在则插入新套餐/活动
 *   - 不会删除已有记录（如果从 YAML 中移除某个套餐，DB 中仍保留）
 *
 * 为什么只在 dev/prod 环境执行？
 *   - test 环境使用 H2 内存数据库，不支持 ON DUPLICATE KEY UPDATE（MySQL 特有语法）
 *   - test 环境通过 test-schema.sql 中的 INSERT 语句初始化测试数据
 *
 * 为什么不和 JPA @Entity 或 MyBatis-Plus 的自动建表配合？
 *   - 建表由 Flyway/Liquibase 或 init SQL 管理（当前用 sql/init/01-schema.sql）
 *   - 建表和数据初始化是两个独立生命周期，分开管理更清晰
 */
@Slf4j
@Component
@org.springframework.context.annotation.Profile({"dev", "prod"})
@RequiredArgsConstructor
public class MembershipDataInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;
    /** YAML 中配置的套餐和活动数据源 */
    private final MembershipProperties properties;

    /**
     * 套餐 Upsert SQL。
     * 为什么用 ON DUPLICATE KEY UPDATE？
     *   - 幂等操作：多次启动不会报重复插入错误
     *   - 数据同步：运营改 YAML 重启后自动更新 DB
     *   - code 字段有唯一索引，作为 Upsert 的匹配键
     */
    private static final String UPSERT_PLAN_SQL = """
            INSERT INTO t_membership_plan (code, name, price, duration_months, status)
            VALUES (?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE
                name = VALUES(name),
                price = VALUES(price),
                duration_months = VALUES(duration_months),
                status = VALUES(status)
            """;

    /**
     * 营销活动 Upsert SQL。
     * valid_from/valid_to 限制了活动的生效时间窗口。
     */
    private static final String UPSERT_PROMOTION_SQL = """
            INSERT INTO t_promotion_rule (code, applicable_plan_code, gift_months, valid_from, valid_to, max_uses_per_user, enabled)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE
                applicable_plan_code = VALUES(applicable_plan_code),
                gift_months = VALUES(gift_months),
                valid_from = VALUES(valid_from),
                valid_to = VALUES(valid_to),
                max_uses_per_user = VALUES(max_uses_per_user),
                enabled = VALUES(enabled)
            """;

    /**
     * ApplicationRunner 入口点。
     * 在所有 Bean 初始化完成后、应用开始处理请求之前执行。
     * 为什么不是 @PostConstruct？
     *   - ApplicationRunner 在所有 Bean 初始化之后才执行
     *   - 此时 JdbcTemplate 肯定已经注入完毕
     *   - 如果某个 Bean 的 @PostConstruct 依赖了 DB 中的套餐数据，
     *     用 ApplicationRunner 更可靠
     */
    @Override
    public void run(ApplicationArguments args) {
        syncPlans();
        syncPromotions();
    }

    /**
     * 同步套餐配置到数据库。
     * YAML 中的 enabled 字段映射为 DB 的 status（1=上架, 0=下架）。
     */
    private void syncPlans() {
        for (MembershipProperties.PlanConfig plan : properties.getPlans()) {
            int status = Boolean.TRUE.equals(plan.getEnabled()) ? 1 : 0;
            jdbcTemplate.update(UPSERT_PLAN_SQL,
                    plan.getCode(), plan.getName(), plan.getPrice(),
                    plan.getDurationMonths(), status);
            log.info("套餐同步完成: code={}, name={}, price={}, durationMonths={}, enabled={}",
                    plan.getCode(), plan.getName(), plan.getPrice(),
                    plan.getDurationMonths(), plan.getEnabled());
        }
    }

    /**
     * 同步营销活动配置到数据库。
     * YAML 中的 enabled 字段映射为 DB 的 enabled（1=启用, 0=禁用）。
     * validFrom/validTo 定义了活动的生效时间窗口 —— 即使 enabled=1，
     * 如果当前时间不在窗口内，活动也不会生效（由 PromotionRule.isActive() 进一步判断）。
     */
    private void syncPromotions() {
        for (MembershipProperties.PromotionConfig promo : properties.getPromotions()) {
            int enabled = Boolean.TRUE.equals(promo.getEnabled()) ? 1 : 0;
            jdbcTemplate.update(UPSERT_PROMOTION_SQL,
                    promo.getCode(), promo.getApplicablePlanCode(), promo.getGiftMonths(),
                    promo.getValidFrom(), promo.getValidTo(),
                    promo.getMaxUsesPerUser(), enabled);
            log.info("活动同步完成: code={}, applicablePlanCode={}, giftMonths={}, validFrom={}, validTo={}",
                    promo.getCode(), promo.getApplicablePlanCode(), promo.getGiftMonths(),
                    promo.getValidFrom(), promo.getValidTo());
        }
    }
}

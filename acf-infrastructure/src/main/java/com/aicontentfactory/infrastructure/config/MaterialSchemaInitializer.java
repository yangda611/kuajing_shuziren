package com.aicontentfactory.infrastructure.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Order(0)
@Component
@RequiredArgsConstructor
public class MaterialSchemaInitializer implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) {
        addColumn("t_material", "owner_user_id BIGINT");
        addColumn("t_material", "scope VARCHAR(20) NOT NULL DEFAULT 'USER'");
        addColumn("t_material", "category VARCHAR(80)");
        addColumn("t_material", "display_name VARCHAR(100)");
        addColumn("t_material", "storage_key VARCHAR(500)");
        addColumn("t_material", "bucket VARCHAR(100)");
        addColumn("t_material", "size_bytes BIGINT");
        addColumn("t_material", "etag VARCHAR(120)");
        addColumn("t_material", "mime_type VARCHAR(100)");
        addColumn("t_material", "thumbnail_url VARCHAR(500)");
        addColumn("t_material", "status VARCHAR(20) NOT NULL DEFAULT 'ONLINE'");
        addColumn("t_material", "sort_order INT DEFAULT 0");
        addColumn("t_material", "tags VARCHAR(500)");
        addColumn("t_task_job", "user_id BIGINT");
        addColumn("t_task_job", "result_json TEXT");
        addColumn("t_task_job", "error_message TEXT");
        alterColumn("ALTER TABLE t_voice_profile MODIFY COLUMN provider_voice_id VARCHAR(500)", "t_voice_profile.provider_voice_id");
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS t_material_quota (
                    id BIGINT PRIMARY KEY AUTO_INCREMENT,
                    user_id BIGINT NOT NULL UNIQUE,
                    avatar_video_limit INT NOT NULL DEFAULT 1,
                    audio_limit INT NOT NULL DEFAULT 3,
                    create_time DATETIME DEFAULT CURRENT_TIMESTAMP,
                    update_time DATETIME DEFAULT CURRENT_TIMESTAMP
                )
                """);
        try {
            jdbcTemplate.update("UPDATE t_material SET scope = 'USER' WHERE scope IS NULL");
            jdbcTemplate.update("UPDATE t_material SET owner_user_id = user_id WHERE owner_user_id IS NULL");
            jdbcTemplate.update("UPDATE t_material SET status = 'ONLINE' WHERE status IS NULL");
            jdbcTemplate.update("""
                    UPDATE t_material
                    SET url = CONCAT('r2://', bucket, '/', storage_key)
                    WHERE scope = 'USER'
                      AND storage_key IS NOT NULL AND storage_key <> ''
                      AND bucket IS NOT NULL AND bucket <> '' AND bucket <> 'local'
                    """);
        } catch (Exception e) {
            log.debug("Material schema backfill skipped: {}", e.getMessage());
        }
        addIndex("CREATE INDEX idx_storage_key_scope ON t_material(storage_key, scope)", "idx_storage_key_scope");
        addIndex("CREATE INDEX idx_task_user_type_status ON t_task_job(user_id, task_type, status)", "idx_task_user_type_status");
    }

    private void addColumn(String table, String columnDefinition) {
        String column = columnDefinition.split("\\s+")[0];
        try {
            jdbcTemplate.queryForList("SELECT " + column + " FROM " + table + " WHERE 1 = 0");
        } catch (Exception e) {
            try {
                jdbcTemplate.execute("ALTER TABLE " + table + " ADD COLUMN " + columnDefinition);
                log.info("Added missing column: {}.{}", table, column);
            } catch (Exception alterException) {
                log.debug("Column add skipped: {}.{} {}", table, column, alterException.getMessage());
            }
        }
    }

    private void addIndex(String sql, String name) {
        try {
            jdbcTemplate.execute(sql);
            log.info("Added missing index: {}", name);
        } catch (Exception e) {
            log.debug("Index add skipped: {} {}", name, e.getMessage());
        }
    }

    private void alterColumn(String sql, String name) {
        try {
            jdbcTemplate.execute(sql);
            log.info("Altered column: {}", name);
        } catch (Exception e) {
            log.debug("Column alter skipped: {} {}", name, e.getMessage());
        }
    }
}

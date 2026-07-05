package com.aicontentfactory.infrastructure.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;

/**
 * 为旧部署补齐内容草稿元数据列。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ContentDraftSchemaInitializer implements ApplicationRunner {

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        addColumnIfMissing("video_title", "ALTER TABLE t_content_draft ADD COLUMN video_title VARCHAR(500)");
        addColumnIfMissing("author", "ALTER TABLE t_content_draft ADD COLUMN author VARCHAR(255)");
        addColumnIfMissing("optimization_platform", "ALTER TABLE t_content_draft ADD COLUMN optimization_platform VARCHAR(30)");
    }

    private void addColumnIfMissing(String columnName, String ddl) throws Exception {
        if (hasColumn(columnName)) {
            return;
        }
        jdbcTemplate.execute(ddl);
        log.info("内容草稿表已补齐字段: {}", columnName);
    }

    private boolean hasColumn(String columnName) throws Exception {
        try (Connection connection = dataSource.getConnection();
             ResultSet rs = connection.getMetaData().getColumns(null, null, "t_content_draft", columnName)) {
            if (rs.next()) {
                return true;
            }
        }
        try (Connection connection = dataSource.getConnection();
             ResultSet rs = connection.getMetaData().getColumns(null, null, "T_CONTENT_DRAFT", columnName.toUpperCase())) {
            return rs.next();
        }
    }
}

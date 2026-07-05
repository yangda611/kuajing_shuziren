package com.aicontentfactory.infrastructure.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserRoleDataInitializer implements ApplicationRunner {

    public static final String SUPER_ADMIN_PHONE = "15656561521";

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    @Override
    public void run(ApplicationArguments args) throws Exception {
        ensureRoleColumn();
        jdbcTemplate.update("UPDATE t_user SET role = 'USER' WHERE role IS NULL OR role = ''");
        int updated = jdbcTemplate.update("UPDATE t_user SET role = 'SUPER_ADMIN' WHERE phone = ?", SUPER_ADMIN_PHONE);
        log.info("User role schema ready. superAdminPhone={}, updatedRows={}", SUPER_ADMIN_PHONE, updated);
    }

    private void ensureRoleColumn() throws Exception {
        if (columnExists("t_user", "role")) {
            return;
        }
        jdbcTemplate.execute("ALTER TABLE t_user ADD COLUMN role VARCHAR(20) NOT NULL DEFAULT 'USER'");
        log.info("Added t_user.role column");
    }

    private boolean columnExists(String tableName, String columnName) throws Exception {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            String[] tableCandidates = {tableName, tableName.toUpperCase(), tableName.toLowerCase()};
            String[] columnCandidates = {columnName, columnName.toUpperCase(), columnName.toLowerCase()};
            for (String table : tableCandidates) {
                for (String column : columnCandidates) {
                    try (ResultSet rs = metaData.getColumns(connection.getCatalog(), null, table, column)) {
                        if (rs.next()) {
                            return true;
                        }
                    }
                }
            }
            return false;
        }
    }
}

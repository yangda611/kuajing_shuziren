package com.aicontentfactory.domain.user.model;

import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.assertThat;

class UserTest {
    @Test
    void register_shouldCreateActiveUser() {
        User user = User.register("13800138000", "$2a$10$hashedPassword");
        assertThat(user.getPhone()).isEqualTo("13800138000");
        assertThat(user.getPasswordHash()).isEqualTo("$2a$10$hashedPassword");
        assertThat(user.getStatus()).isEqualTo(1);
        assertThat(user.getRole()).isEqualTo(UserRole.USER);
        assertThat(user.getId()).isNull();
    }

    @Test
    void register_superAdminPhone_shouldCreateSuperAdmin() {
        User user = User.register("15656561521", "$2a$10$hashedPassword");
        assertThat(user.getRole()).isEqualTo(UserRole.SUPER_ADMIN);
    }
}

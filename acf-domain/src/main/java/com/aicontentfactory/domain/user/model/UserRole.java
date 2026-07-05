package com.aicontentfactory.domain.user.model;

public enum UserRole {
    USER,
    ADMIN,
    SUPER_ADMIN;

    public static UserRole from(String value) {
        if (value == null || value.isBlank()) {
            return USER;
        }
        try {
            return UserRole.valueOf(value.trim().toUpperCase());
        } catch (IllegalArgumentException ignored) {
            return USER;
        }
    }

    public boolean canAccessAdmin() {
        return this == ADMIN || this == SUPER_ADMIN;
    }

    public boolean canManageAdmins() {
        return this == SUPER_ADMIN;
    }
}

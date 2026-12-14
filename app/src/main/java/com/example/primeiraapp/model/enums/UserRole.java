package com.example.primeiraapp.model.enums;

import androidx.annotation.Nullable;

import java.util.Map;

/**
 * Papel de autorização do utilizador autenticado, resolvido a partir das custom claims do Firebase.
 */
public enum UserRole {
    VOLUNTEER(false),
    ADMIN(true);

    public static final String ADMIN_CLAIM_KEY = "admin";

    private final boolean adminPrivileges;

    UserRole(boolean adminPrivileges) {
        this.adminPrivileges = adminPrivileges;
    }

    public boolean isAdmin() {
        return adminPrivileges;
    }

    public static UserRole fromClaims(@Nullable Map<String, Object> claims) {
        if (claims != null && Boolean.TRUE.equals(claims.get(ADMIN_CLAIM_KEY))) {
            return ADMIN;
        }
        return VOLUNTEER;
    }
}

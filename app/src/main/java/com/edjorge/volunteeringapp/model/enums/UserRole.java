package com.edjorge.volunteeringapp.model.enums;

import androidx.annotation.Nullable;

import java.util.Map;

public enum UserRole {
    VOLUNTEER(false, false),
    ADMIN(true, false),
    TESTER(true, true);

    public static final String ADMIN_CLAIM_KEY = "admin";
    public static final String TESTER_CLAIM_KEY = "tester";

    private final boolean adminPrivileges;
    private final boolean testerPrivileges;

    UserRole(boolean adminPrivileges, boolean testerPrivileges) {
        this.adminPrivileges = adminPrivileges;
        this.testerPrivileges = testerPrivileges;
    }

    public boolean isAdmin() {
        return adminPrivileges;
    }

    public boolean isTester() {
        return testerPrivileges;
    }

    public static UserRole fromClaims(@Nullable Map<String, Object> claims) {
        if (claims != null && Boolean.TRUE.equals(claims.get(TESTER_CLAIM_KEY))) {
            return TESTER;
        }
        if (claims != null && Boolean.TRUE.equals(claims.get(ADMIN_CLAIM_KEY))) {
            return ADMIN;
        }
        return VOLUNTEER;
    }
}

package com.example.primeiraapp.model;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.primeiraapp.model.enums.UserRole;

import java.util.Objects;

/**
 * Representação de domínio imutável do utilizador autenticado, desacoplando
 * as camadas de domínio e UI do SDK {@code FirebaseUser}.
 */
public final class AuthenticatedUser {
    private final String uid;
    private final String email;
    private final String displayName;
    private final UserRole role;

    public AuthenticatedUser(
            @NonNull String uid,
            @Nullable String email,
            @Nullable String displayName,
            @Nullable UserRole role
    ) {
        if (uid == null || uid.trim().isEmpty()) {
            throw new IllegalArgumentException("O UID do utilizador autenticado é obrigatório.");
        }
        this.uid = uid.trim();
        this.email = email == null ? "" : email.trim();
        this.displayName = displayName == null ? "" : displayName.trim();
        this.role = role == null ? UserRole.VOLUNTEER : role;
    }

    public AuthenticatedUser(@NonNull String uid, @Nullable String email, @Nullable String displayName) {
        this(uid, email, displayName, UserRole.VOLUNTEER);
    }

    public String getUid() {
        return uid;
    }

    public String getEmail() {
        return email;
    }

    public String getDisplayName() {
        return displayName;
    }

    public UserRole getRole() {
        return role;
    }

    public AuthenticatedUser withRole(UserRole resolvedRole) {
        return new AuthenticatedUser(uid, email, displayName, resolvedRole);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof AuthenticatedUser)) return false;
        AuthenticatedUser that = (AuthenticatedUser) o;
        return Objects.equals(uid, that.uid)
                && Objects.equals(email, that.email)
                && Objects.equals(displayName, that.displayName)
                && role == that.role;
    }

    @Override
    public int hashCode() {
        return Objects.hash(uid, email, displayName, role);
    }

    @Override
    public String toString() {
        return "AuthenticatedUser{uid='" + uid + "', email='" + email + "', role=" + role + '}';
    }
}

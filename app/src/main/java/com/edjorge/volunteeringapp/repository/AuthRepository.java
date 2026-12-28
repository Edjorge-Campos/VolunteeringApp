package com.edjorge.volunteeringapp.repository;

import androidx.annotation.Nullable;

import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.enums.UserRole;

public interface AuthRepository {

    @Nullable
    AuthenticatedUser getCurrentUser();

    void verifyAuthenticatedSession(ResultCallback<AuthenticatedUser> callback);

    void verifyAdminSession(ResultCallback<AuthenticatedUser> callback);

    void verifyTesterSession(ResultCallback<AuthenticatedUser> callback);

    void resolveCurrentUserRole(ResultCallback<UserRole> callback);

    void createUser(String email, String password, ResultCallback<AuthenticatedUser> callback);

    default void createUser(
            String displayName,
            String email,
            String password,
            ResultCallback<AuthenticatedUser> callback
    ) {
        createUser(email, password, callback);
    }

    void signIn(String email, String password, ResultCallback<AuthenticatedUser> callback);

    void sendPasswordResetEmail(String email, ResultCallback<Void> callback);

    void signOut();
}

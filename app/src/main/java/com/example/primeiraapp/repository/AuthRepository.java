package com.example.primeiraapp.repository;

import androidx.annotation.Nullable;

import com.example.primeiraapp.model.AuthenticatedUser;
import com.example.primeiraapp.model.enums.UserRole;

public interface AuthRepository {

    @Nullable
    AuthenticatedUser getCurrentUser();

    void verifyAuthenticatedSession(ResultCallback<AuthenticatedUser> callback);

    void verifyAdminSession(ResultCallback<AuthenticatedUser> callback);

    void resolveCurrentUserRole(ResultCallback<UserRole> callback);

    void createUser(String email, String password, ResultCallback<AuthenticatedUser> callback);

    void signIn(String email, String password, ResultCallback<AuthenticatedUser> callback);

    void signOut();
}

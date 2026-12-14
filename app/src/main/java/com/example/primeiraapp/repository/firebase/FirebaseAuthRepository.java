package com.example.primeiraapp.repository.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.primeiraapp.model.AuthException;
import com.example.primeiraapp.model.AuthenticatedUser;
import com.example.primeiraapp.model.enums.UserRole;
import com.example.primeiraapp.repository.AuthRepository;
import com.example.primeiraapp.repository.ResultCallback;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

/**
 * Implementação de {@link AuthRepository} suportada pelo Firebase Authentication.
 */
public class FirebaseAuthRepository implements AuthRepository {

    private final FirebaseAuth auth;

    public FirebaseAuthRepository() {
        this(FirebaseAuth.getInstance());
    }

    public FirebaseAuthRepository(@NonNull FirebaseAuth auth) {
        this.auth = auth;
    }

    @Override
    @Nullable
    public AuthenticatedUser getCurrentUser() {
        return toAuthenticatedUser(auth.getCurrentUser());
    }

    @Override
    public void resolveCurrentUserRole(ResultCallback<UserRole> callback) {
        FirebaseUser currentUser = auth.getCurrentUser();
        if (currentUser == null) {
            callback.onSuccess(UserRole.VOLUNTEER);
            return;
        }
        currentUser.getIdToken(false)
                .addOnSuccessListener(tokenResult ->
                        callback.onSuccess(UserRole.fromClaims(tokenResult.getClaims()))
                )
                .addOnFailureListener(error -> callback.onSuccess(UserRole.VOLUNTEER));
    }

    @Override
    public void createUser(String email, String password, ResultCallback<AuthenticatedUser> callback) {
        auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        callback.onError(FirebaseAuthErrorMapper.toRegisterException(task.getException()));
                        return;
                    }
                    AuthenticatedUser user = getCurrentUser();
                    if (user == null) {
                        callback.onError(new AuthException("A conta foi criada, mas a sessão não ficou disponível."));
                        return;
                    }
                    callback.onSuccess(user);
                });
    }

    @Override
    public void signIn(String email, String password, ResultCallback<AuthenticatedUser> callback) {
        auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        callback.onError(FirebaseAuthErrorMapper.toLoginException(task.getException()));
                        return;
                    }
                    AuthenticatedUser user = getCurrentUser();
                    if (user == null) {
                        callback.onError(new AuthException("A sessão não ficou disponível."));
                        return;
                    }
                    callback.onSuccess(user);
                });
    }

    @Override
    public void signOut() {
        auth.signOut();
    }

    @Nullable
    private static AuthenticatedUser toAuthenticatedUser(@Nullable FirebaseUser firebaseUser) {
        if (firebaseUser == null || firebaseUser.getUid().trim().isEmpty()) {
            return null;
        }
        return new AuthenticatedUser(
                firebaseUser.getUid(),
                firebaseUser.getEmail(),
                firebaseUser.getDisplayName()
        );
    }
}

package com.example.primeiraapp.repository.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.primeiraapp.model.AuthException;
import com.example.primeiraapp.model.AuthenticatedUser;
import com.example.primeiraapp.model.enums.UserRole;
import com.example.primeiraapp.repository.AuthRepository;
import com.example.primeiraapp.repository.ResultCallback;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

/**
 * Implementação de {@link AuthRepository} suportada pelo Firebase Authentication e Cloud Firestore.
 * Impõe política estrita de acesso exclusivo a administradores com conta válida na Firebase.
 */
public class FirebaseAuthRepository implements AuthRepository {

    public static final String ADMIN_ONLY_ACCESS_MESSAGE =
            "Acesso restrito. Apenas administradores com conta autorizada na Firebase podem iniciar sessão.";
    public static final String REGISTRATION_DISABLED_MESSAGE =
            "O registo público está desativado. As contas de administrador são criadas na Firebase.";
    private static final String TRANSIENT_NETWORK_MESSAGE =
            "Sem ligação ao serviço. Verifica a tua ligação à internet e tenta novamente.";

    private static volatile String verifiedAdminUid = null;

    private final FirebaseAuth auth;
    @Nullable
    private final FirebaseFirestore injectedFirestore;

    public FirebaseAuthRepository() {
        this(FirebaseAuth.getInstance(), null);
    }

    public FirebaseAuthRepository(@NonNull FirebaseAuth auth, @Nullable FirebaseFirestore firestore) {
        this.auth = auth;
        this.injectedFirestore = firestore;
    }

    @Override
    @Nullable
    public AuthenticatedUser getCurrentUser() {
        return toAuthenticatedUser(auth.getCurrentUser(), UserRole.VOLUNTEER);
    }

    @Override
    public void verifyAdminSession(ResultCallback<AuthenticatedUser> callback) {
        verifyAdminAuthorization(false, callback);
    }

    @Override
    public void resolveCurrentUserRole(ResultCallback<UserRole> callback) {
        verifyAdminAuthorization(false, new ResultCallback<AuthenticatedUser>() {
            @Override
            public void onSuccess(AuthenticatedUser user) {
                callback.onSuccess(UserRole.ADMIN);
            }

            @Override
            public void onError(Exception error) {
                callback.onSuccess(UserRole.VOLUNTEER);
            }
        });
    }

    @Override
    public void createUser(String email, String password, ResultCallback<AuthenticatedUser> callback) {
        // Auto-registo bloqueado por política de segurança: apenas contas de admin pré-registadas na Firebase são aceites.
        callback.onError(new AuthException(REGISTRATION_DISABLED_MESSAGE));
    }

    @Override
    public void signIn(String email, String password, ResultCallback<AuthenticatedUser> callback) {
        auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        callback.onError(FirebaseAuthErrorMapper.toLoginException(task.getException()));
                        return;
                    }
                    verifyAdminAuthorization(true, callback);
                });
    }

    @Override
    public void signOut() {
        verifiedAdminUid = null;
        auth.signOut();
        if (injectedFirestore == null) {
            FirestoreClientProvider.clearSessionCache();
        }
    }

    private void verifyAdminAuthorization(boolean forceTokenRefresh, ResultCallback<AuthenticatedUser> callback) {
        FirebaseUser firebaseUser = auth.getCurrentUser();
        if (firebaseUser == null || firebaseUser.getUid().trim().isEmpty()) {
            verifiedAdminUid = null;
            callback.onError(new AuthException("A sessão expirou. Inicia sessão novamente."));
            return;
        }

        firebaseUser.getIdToken(forceTokenRefresh)
                .addOnSuccessListener(tokenResult -> {
                    if (UserRole.fromClaims(tokenResult.getClaims()).isAdmin()) {
                        completeVerifiedAdmin(firebaseUser, callback);
                        return;
                    }
                    checkAdminRecordInFirestore(firebaseUser, forceTokenRefresh, callback);
                })
                .addOnFailureListener(error -> {
                    if (!forceTokenRefresh && isTransientConnectivityError(error) && isPreviouslyVerifiedAdmin(firebaseUser)) {
                        completeVerifiedAdmin(firebaseUser, callback);
                        return;
                    }
                    checkAdminRecordInFirestore(firebaseUser, forceTokenRefresh, callback);
                });
    }

    private void checkAdminRecordInFirestore(
            FirebaseUser firebaseUser,
            boolean isSignInAttempt,
            ResultCallback<AuthenticatedUser> callback
    ) {
        String uid = firebaseUser.getUid().trim();
        FirebaseFirestore db = getFirestore();

        db.collection(FirestoreSchema.Admins.COLLECTION)
                .document(uid)
                .get()
                .addOnSuccessListener(adminDoc -> {
                    if (adminDoc.exists()
                            && !Boolean.FALSE.equals(adminDoc.getBoolean(FirestoreSchema.Admins.FIELD_ACTIVE))) {
                        completeVerifiedAdmin(firebaseUser, callback);
                        return;
                    }
                    checkAdminFlagInUserProfile(db, firebaseUser, isSignInAttempt, callback);
                })
                .addOnFailureListener(error -> {
                    if (isTransientConnectivityError(error)) {
                        handleTransientVerificationFailure(firebaseUser, isSignInAttempt, callback);
                        return;
                    }
                    checkAdminFlagInUserProfile(db, firebaseUser, isSignInAttempt, callback);
                });
    }

    private void checkAdminFlagInUserProfile(
            FirebaseFirestore db,
            FirebaseUser firebaseUser,
            boolean isSignInAttempt,
            ResultCallback<AuthenticatedUser> callback
    ) {
        String uid = firebaseUser.getUid().trim();
        db.collection(FirestoreSchema.Users.COLLECTION)
                .document(uid)
                .get()
                .addOnSuccessListener(userDoc -> {
                    boolean hasAdminRole = userDoc.exists() && (
                            FirestoreSchema.Users.ROLE_ADMIN_VALUE.equalsIgnoreCase(
                                    userDoc.getString(FirestoreSchema.Users.FIELD_ROLE))
                                    || Boolean.TRUE.equals(userDoc.getBoolean(FirestoreSchema.Users.FIELD_ADMIN))
                                    || Boolean.TRUE.equals(userDoc.getBoolean(FirestoreSchema.Users.FIELD_IS_ADMIN))
                    );
                    if (hasAdminRole) {
                        completeVerifiedAdmin(firebaseUser, callback);
                        return;
                    }
                    denyUnauthorizedSession(callback);
                })
                .addOnFailureListener(error -> {
                    if (isTransientConnectivityError(error)) {
                        handleTransientVerificationFailure(firebaseUser, isSignInAttempt, callback);
                        return;
                    }
                    denyUnauthorizedSession(callback);
                });
    }

    private void completeVerifiedAdmin(
            FirebaseUser firebaseUser,
            ResultCallback<AuthenticatedUser> callback
    ) {
        AuthenticatedUser adminUser = toAuthenticatedUser(firebaseUser, UserRole.ADMIN);
        if (adminUser != null) {
            verifiedAdminUid = adminUser.getUid();
            callback.onSuccess(adminUser);
        } else {
            denyUnauthorizedSession(callback);
        }
    }

    private void handleTransientVerificationFailure(
            FirebaseUser firebaseUser,
            boolean isSignInAttempt,
            ResultCallback<AuthenticatedUser> callback
    ) {
        if (!isSignInAttempt && isPreviouslyVerifiedAdmin(firebaseUser)) {
            completeVerifiedAdmin(firebaseUser, callback);
            return;
        }
        if (isSignInAttempt) {
            signOut();
        }
        callback.onError(new AuthException(TRANSIENT_NETWORK_MESSAGE));
    }

    private static boolean isPreviouslyVerifiedAdmin(FirebaseUser firebaseUser) {
        String cachedUid = verifiedAdminUid;
        return cachedUid != null
                && !cachedUid.isEmpty()
                && cachedUid.equals(firebaseUser.getUid().trim());
    }

    public static boolean isTransientConnectivityError(@Nullable Exception error) {
        if (error == null) {
            return false;
        }
        if (error instanceof FirebaseNetworkException) {
            return true;
        }
        if (error instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException.Code code = ((FirebaseFirestoreException) error).getCode();
            return code != null && isTransientFirestoreCodeName(code.name());
        }
        return false;
    }

    public static boolean isTransientFirestoreCodeName(@Nullable String codeName) {
        if (codeName == null) {
            return false;
        }
        switch (codeName) {
            case "UNAVAILABLE":
            case "DEADLINE_EXCEEDED":
            case "ABORTED":
            case "CANCELLED":
            case "INTERNAL":
            case "UNKNOWN":
                return true;
            default:
                return false;
        }
    }

    private void denyUnauthorizedSession(ResultCallback<AuthenticatedUser> callback) {
        signOut();
        callback.onError(new AuthException(ADMIN_ONLY_ACCESS_MESSAGE));
    }

    private FirebaseFirestore getFirestore() {
        return injectedFirestore != null ? injectedFirestore : FirestoreClientProvider.getInstance();
    }

    @Nullable
    private static AuthenticatedUser toAuthenticatedUser(@Nullable FirebaseUser firebaseUser, UserRole role) {
        if (firebaseUser == null || firebaseUser.getUid().trim().isEmpty()) {
            return null;
        }
        return new AuthenticatedUser(
                firebaseUser.getUid(),
                firebaseUser.getEmail(),
                firebaseUser.getDisplayName(),
                role
        );
    }
}

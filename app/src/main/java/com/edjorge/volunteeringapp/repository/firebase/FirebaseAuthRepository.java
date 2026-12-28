package com.edjorge.volunteeringapp.repository.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.edjorge.volunteeringapp.domain.EmailValidator;
import com.edjorge.volunteeringapp.model.AuthException;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.enums.UserRole;
import com.edjorge.volunteeringapp.repository.AuthRepository;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

public class FirebaseAuthRepository implements AuthRepository {

    public static final String ADMIN_ONLY_ACCESS_MESSAGE =
            "Esta área está reservada a administradores autorizados.";
    public static final String REGISTRATION_DISABLED_MESSAGE =
            "O registo público está desativado. Pede a um administrador para criar a tua conta na Firebase.";
    private static final String TRANSIENT_NETWORK_MESSAGE =
            "Sem ligação ao serviço. Verifica a tua ligação à internet e tenta novamente.";

    private static volatile String verifiedAdminUid = null;
    private static volatile String verifiedSessionUid = null;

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
        FirebaseUser firebaseUser = auth.getCurrentUser();
        if (firebaseUser == null) {
            return null;
        }
        UserRole role = firebaseUser.getUid().equals(verifiedAdminUid)
                ? UserRole.ADMIN
                : UserRole.VOLUNTEER;
        return toAuthenticatedUser(firebaseUser, role);
    }

    @Override
    public void verifyAuthenticatedSession(ResultCallback<AuthenticatedUser> callback) {
        verifyAuthenticatedAuthorization(false, callback);
    }

    @Override
    public void verifyAdminSession(ResultCallback<AuthenticatedUser> callback) {
        verifyAuthenticatedSession(new ResultCallback<AuthenticatedUser>() {
            @Override
            public void onSuccess(AuthenticatedUser user) {
                if (user.getRole().isAdmin()) {
                    callback.onSuccess(user);
                } else {
                    callback.onError(new AuthException(ADMIN_ONLY_ACCESS_MESSAGE));
                }
            }

            @Override
            public void onError(Exception error) {
                callback.onError(error);
            }
        });
    }

    @Override
    public void resolveCurrentUserRole(ResultCallback<UserRole> callback) {
        verifyAuthenticatedSession(new ResultCallback<AuthenticatedUser>() {
            @Override
            public void onSuccess(AuthenticatedUser user) {
                callback.onSuccess(user.getRole());
            }

            @Override
            public void onError(Exception error) {
                callback.onError(error);
            }
        });
    }

    @Override
    public void createUser(String email, String password, ResultCallback<AuthenticatedUser> callback) {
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
                    verifyAuthenticatedAuthorization(true, callback);
                });
    }

    @Override
    public void sendPasswordResetEmail(String email, ResultCallback<Void> callback) {
        String cleanEmail = email == null ? "" : email.trim();
        if (!EmailValidator.isValid(cleanEmail)) {
            callback.onError(new AuthException("Introduz um email válido."));
            return;
        }
        auth.sendPasswordResetEmail(cleanEmail)
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        callback.onSuccess(null);
                        return;
                    }
                    Exception error = task.getException();
                    if (error instanceof FirebaseAuthInvalidUserException) {
                        callback.onSuccess(null);
                        return;
                    }
                    if (error instanceof FirebaseAuthException
                            && "ERROR_USER_NOT_FOUND".equals(((FirebaseAuthException) error).getErrorCode())) {
                        callback.onSuccess(null);
                        return;
                    }
                    callback.onError(new AuthException(
                            FirebaseAuthErrorMapper.toPasswordResetMessage(error),
                            error
                    ));
                });
    }

    @Override
    public void signOut() {
        verifiedAdminUid = null;
        verifiedSessionUid = null;
        auth.signOut();
        if (injectedFirestore == null) {
            FirestoreClientProvider.clearSessionCache();
        }
    }

    private void verifyAuthenticatedAuthorization(
            boolean forceTokenRefresh,
            ResultCallback<AuthenticatedUser> callback
    ) {
        FirebaseUser firebaseUser = auth.getCurrentUser();
        if (firebaseUser == null || firebaseUser.getUid().trim().isEmpty()) {
            verifiedAdminUid = null;
            verifiedSessionUid = null;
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
                    if (!forceTokenRefresh && isTransientConnectivityError(error)
                            && isPreviouslyVerifiedUser(firebaseUser)) {
                        callback.onSuccess(getCurrentUser());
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
                        handleTransientVerificationFailure(firebaseUser, isSignInAttempt, callback, error);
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
                    completeVerifiedVolunteer(firebaseUser, callback);
                })
                .addOnFailureListener(error -> {
                    if (isTransientConnectivityError(error)) {
                        handleTransientVerificationFailure(firebaseUser, isSignInAttempt, callback, error);
                        return;
                    }
                    callback.onError(error);
                });
    }

    private void completeVerifiedAdmin(
            FirebaseUser firebaseUser,
            ResultCallback<AuthenticatedUser> callback
    ) {
        AuthenticatedUser adminUser = toAuthenticatedUser(firebaseUser, UserRole.ADMIN);
        if (adminUser != null) {
            verifiedAdminUid = adminUser.getUid();
            verifiedSessionUid = adminUser.getUid();
            callback.onSuccess(adminUser);
        } else {
            denyUnauthorizedSession(callback);
        }
    }

    private void completeVerifiedVolunteer(
            FirebaseUser firebaseUser,
            ResultCallback<AuthenticatedUser> callback
    ) {
        AuthenticatedUser user = toAuthenticatedUser(firebaseUser, UserRole.VOLUNTEER);
        if (user == null) {
            callback.onError(new AuthException("A sessão expirou. Inicia sessão novamente."));
            return;
        }
        verifiedAdminUid = null;
        verifiedSessionUid = user.getUid();
        callback.onSuccess(user);
    }

    private void handleTransientVerificationFailure(
            FirebaseUser firebaseUser,
            boolean isSignInAttempt,
            ResultCallback<AuthenticatedUser> callback,
            Exception error
    ) {
        if (!isSignInAttempt && isPreviouslyVerifiedUser(firebaseUser)) {
            callback.onSuccess(getCurrentUser());
            return;
        }
        if (isSignInAttempt) {
            signOut();
        }
        callback.onError(new AuthException(TRANSIENT_NETWORK_MESSAGE, error));
    }

    private static boolean isPreviouslyVerifiedUser(FirebaseUser firebaseUser) {
        String cachedUid = verifiedSessionUid;
        return firebaseUser != null
                && cachedUid != null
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

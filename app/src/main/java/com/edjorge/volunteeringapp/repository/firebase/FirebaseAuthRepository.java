package com.edjorge.volunteeringapp.repository.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.edjorge.volunteeringapp.domain.EmailValidator;
import com.edjorge.volunteeringapp.model.AuthException;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.enums.UserRole;
import com.edjorge.volunteeringapp.repository.AuthRepository;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.util.AppLogger;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

public class FirebaseAuthRepository implements AuthRepository {

    private static final String TAG = "FirebaseAuthRepository";

    public static final String ADMIN_ONLY_ACCESS_MESSAGE =
            "Esta área está reservada a administradores autorizados.";
    public static final String TESTER_ONLY_ACCESS_MESSAGE =
            "Esta área está reservada a contas de tester.";
    private static final String TRANSIENT_NETWORK_MESSAGE =
            "Sem ligação ao serviço. Verifica a tua ligação à internet e tenta novamente.";

    private static volatile String verifiedTesterUid = null;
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
        String uid = firebaseUser.getUid();
        UserRole role;
        if (uid.equals(verifiedTesterUid)) {
            role = UserRole.TESTER;
        } else if (uid.equals(verifiedAdminUid)) {
            role = UserRole.ADMIN;
        } else {
            role = UserRole.VOLUNTEER;
        }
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
    public void verifyTesterSession(ResultCallback<AuthenticatedUser> callback) {
        verifyAuthenticatedSession(new ResultCallback<AuthenticatedUser>() {
            @Override
            public void onSuccess(AuthenticatedUser user) {
                if (user.getRole().isTester()) {
                    callback.onSuccess(user);
                } else {
                    callback.onError(new AuthException(TESTER_ONLY_ACCESS_MESSAGE));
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
        createUser("", email, password, callback);
    }

    @Override
    public void createUser(
            String displayName,
            String email,
            String password,
            ResultCallback<AuthenticatedUser> callback
    ) {
        String cleanEmail = email == null ? "" : email.trim();
        String cleanName = displayName == null ? "" : displayName.trim();
        auth.createUserWithEmailAndPassword(cleanEmail, password)
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        AppLogger.e(TAG, "Erro ao criar conta na Firebase", task.getException());
                        callback.onError(FirebaseAuthErrorMapper.toRegisterException(task.getException()));
                        return;
                    }
                    FirebaseUser firebaseUser = auth.getCurrentUser();
                    if (firebaseUser == null && task.getResult() != null) {
                        firebaseUser = task.getResult().getUser();
                    }
                    if (firebaseUser == null || firebaseUser.getUid().trim().isEmpty()) {
                        callback.onError(new AuthException(
                                "A conta foi criada, mas a sessão não ficou disponível. Tenta iniciar sessão."
                        ));
                        return;
                    }
                    FirebaseUser createdUser = firebaseUser;
                    if (!cleanName.isEmpty()) {
                        UserProfileChangeRequest profileUpdate = new UserProfileChangeRequest.Builder()
                                .setDisplayName(cleanName)
                                .build();
                        createdUser.updateProfile(profileUpdate)
                                .addOnCompleteListener(profileTask ->
                                        completeVerifiedVolunteer(createdUser, cleanName, callback)
                                );
                    } else {
                        completeVerifiedVolunteer(createdUser, null, callback);
                    }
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
        verifiedTesterUid = null;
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
            verifiedTesterUid = null;
            verifiedAdminUid = null;
            verifiedSessionUid = null;
            callback.onError(new AuthException("A sessão expirou. Inicia sessão novamente."));
            return;
        }

        firebaseUser.getIdToken(forceTokenRefresh)
                .addOnSuccessListener(tokenResult -> {
                    UserRole claimRole = UserRole.fromClaims(tokenResult.getClaims());
                    if (claimRole.isTester()) {
                        completeVerifiedTester(firebaseUser, callback);
                        return;
                    }
                    checkTesterRecordInFirestore(firebaseUser, claimRole.isAdmin(), forceTokenRefresh, callback);
                })
                .addOnFailureListener(error -> {
                    if (!forceTokenRefresh && isTransientConnectivityError(error)
                            && isPreviouslyVerifiedUser(firebaseUser)) {
                        callback.onSuccess(getCurrentUser());
                        return;
                    }
                    checkTesterRecordInFirestore(firebaseUser, false, forceTokenRefresh, callback);
                });
    }

    private void checkTesterRecordInFirestore(
            FirebaseUser firebaseUser,
            boolean hasAdminClaim,
            boolean isSignInAttempt,
            ResultCallback<AuthenticatedUser> callback
    ) {
        String uid = firebaseUser.getUid().trim();
        FirebaseFirestore db = getFirestore();

        db.collection(FirestoreSchema.Testers.COLLECTION)
                .document(uid)
                .get()
                .addOnSuccessListener(testerDoc -> {
                    if (testerDoc.exists()
                            && !Boolean.FALSE.equals(testerDoc.getBoolean(FirestoreSchema.Testers.FIELD_ACTIVE))) {
                        completeVerifiedTester(firebaseUser, callback);
                        return;
                    }
                    checkRoleFlagsInUserProfile(db, firebaseUser, hasAdminClaim, isSignInAttempt, callback);
                })
                .addOnFailureListener(error -> {
                    if (isTransientConnectivityError(error)) {
                        handleTransientVerificationFailure(firebaseUser, isSignInAttempt, callback, error);
                        return;
                    }
                    checkRoleFlagsInUserProfile(db, firebaseUser, hasAdminClaim, isSignInAttempt, callback);
                });
    }

    private void checkRoleFlagsInUserProfile(
            FirebaseFirestore db,
            FirebaseUser firebaseUser,
            boolean hasAdminClaim,
            boolean isSignInAttempt,
            ResultCallback<AuthenticatedUser> callback
    ) {
        String uid = firebaseUser.getUid().trim();
        db.collection(FirestoreSchema.Users.COLLECTION)
                .document(uid)
                .get()
                .addOnSuccessListener(userDoc -> {
                    boolean hasTesterRole = userDoc.exists() && (
                            FirestoreSchema.Users.ROLE_TESTER_VALUE.equalsIgnoreCase(
                                    userDoc.getString(FirestoreSchema.Users.FIELD_ROLE))
                                    || Boolean.TRUE.equals(userDoc.getBoolean(FirestoreSchema.Users.FIELD_TESTER))
                                    || Boolean.TRUE.equals(userDoc.getBoolean(FirestoreSchema.Users.FIELD_IS_TESTER))
                    );
                    if (hasTesterRole) {
                        completeVerifiedTester(firebaseUser, callback);
                        return;
                    }
                    boolean hasAdminRole = userDoc.exists() && (
                            FirestoreSchema.Users.ROLE_ADMIN_VALUE.equalsIgnoreCase(
                                    userDoc.getString(FirestoreSchema.Users.FIELD_ROLE))
                                    || Boolean.TRUE.equals(userDoc.getBoolean(FirestoreSchema.Users.FIELD_ADMIN))
                                    || Boolean.TRUE.equals(userDoc.getBoolean(FirestoreSchema.Users.FIELD_IS_ADMIN))
                    );
                    if (hasAdminClaim || hasAdminRole) {
                        completeVerifiedAdmin(firebaseUser, callback);
                        return;
                    }
                    checkAdminRecordInFirestore(db, firebaseUser, isSignInAttempt, callback);
                })
                .addOnFailureListener(error -> {
                    if (isTransientConnectivityError(error)) {
                        handleTransientVerificationFailure(firebaseUser, isSignInAttempt, callback, error);
                        return;
                    }
                    if (hasAdminClaim) {
                        completeVerifiedAdmin(firebaseUser, callback);
                        return;
                    }
                    checkAdminRecordInFirestore(db, firebaseUser, isSignInAttempt, callback);
                });
    }

    private void checkAdminRecordInFirestore(
            FirebaseFirestore db,
            FirebaseUser firebaseUser,
            boolean isSignInAttempt,
            ResultCallback<AuthenticatedUser> callback
    ) {
        String uid = firebaseUser.getUid().trim();
        db.collection(FirestoreSchema.Admins.COLLECTION)
                .document(uid)
                .get()
                .addOnSuccessListener(adminDoc -> {
                    if (adminDoc.exists()
                            && !Boolean.FALSE.equals(adminDoc.getBoolean(FirestoreSchema.Admins.FIELD_ACTIVE))) {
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

    private void completeVerifiedTester(
            FirebaseUser firebaseUser,
            ResultCallback<AuthenticatedUser> callback
    ) {
        AuthenticatedUser testerUser = toAuthenticatedUser(firebaseUser, UserRole.TESTER);
        if (testerUser != null) {
            verifiedTesterUid = testerUser.getUid();
            verifiedAdminUid = testerUser.getUid();
            verifiedSessionUid = testerUser.getUid();
            callback.onSuccess(testerUser);
        } else {
            denyUnauthorizedSession(callback);
        }
    }

    private void completeVerifiedAdmin(
            FirebaseUser firebaseUser,
            ResultCallback<AuthenticatedUser> callback
    ) {
        AuthenticatedUser adminUser = toAuthenticatedUser(firebaseUser, UserRole.ADMIN);
        if (adminUser != null) {
            verifiedTesterUid = null;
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
        completeVerifiedVolunteer(firebaseUser, null, callback);
    }

    private void completeVerifiedVolunteer(
            FirebaseUser firebaseUser,
            @Nullable String displayNameOverride,
            ResultCallback<AuthenticatedUser> callback
    ) {
        if (firebaseUser == null || firebaseUser.getUid().trim().isEmpty()) {
            callback.onError(new AuthException("A sessão expirou. Inicia sessão novamente."));
            return;
        }
        String effectiveName = (displayNameOverride != null && !displayNameOverride.trim().isEmpty())
                ? displayNameOverride.trim()
                : firebaseUser.getDisplayName();
        AuthenticatedUser user = new AuthenticatedUser(
                firebaseUser.getUid(),
                firebaseUser.getEmail(),
                effectiveName,
                UserRole.VOLUNTEER
        );
        verifiedTesterUid = null;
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

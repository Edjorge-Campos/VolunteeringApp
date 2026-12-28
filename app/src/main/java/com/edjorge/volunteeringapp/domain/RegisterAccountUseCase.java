package com.edjorge.volunteeringapp.domain;

import androidx.annotation.Nullable;

import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.RegisterCredentials;
import com.edjorge.volunteeringapp.model.enums.UserRole;
import com.edjorge.volunteeringapp.repository.AuthRepository;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.UserRepository;
import com.edjorge.volunteeringapp.util.AppLogger;

public final class RegisterAccountUseCase {
    private static final String TAG = "RegisterAccountUseCase";

    private final AuthRepository authRepository;
    @Nullable
    private final UserRepository userRepository;

    public RegisterAccountUseCase(AuthRepository authRepository) {
        this(authRepository, null);
    }

    public RegisterAccountUseCase(AuthRepository authRepository, @Nullable UserRepository userRepository) {
        this.authRepository = authRepository;
        this.userRepository = userRepository;
    }

    public RegisterValidationResult validate(RegisterCredentials credentials) {
        return RegisterCredentialsValidator.validate(credentials);
    }

    public void execute(RegisterCredentials credentials, ResultCallback<AuthenticatedUser> callback) {
        RegisterValidationResult validation = validate(credentials);
        if (!validation.isValid()) {
            callback.onError(new IllegalArgumentException(validation.getFirstError()));
            return;
        }
        authRepository.createUser(
                credentials.getName(),
                credentials.getEmail(),
                credentials.getPassword(),
                new ResultCallback<AuthenticatedUser>() {
                    @Override
                    public void onSuccess(AuthenticatedUser user) {
                        String effectiveName = (user != null
                                && user.getDisplayName() != null
                                && !user.getDisplayName().trim().isEmpty())
                                ? user.getDisplayName()
                                : credentials.getName();
                        AuthenticatedUser volunteerUser = new AuthenticatedUser(
                                user.getUid(),
                                user.getEmail(),
                                effectiveName,
                                UserRole.VOLUNTEER
                        );
                        if (userRepository == null) {
                            callback.onSuccess(volunteerUser);
                            return;
                        }
                        userRepository.createInitialProfile(
                                volunteerUser.getUid(),
                                volunteerUser.getEmail(),
                                credentials.getName(),
                                new ResultCallback<Void>() {
                                    @Override
                                    public void onSuccess(Void result) {
                                        callback.onSuccess(volunteerUser);
                                    }

                                    @Override
                                    public void onError(Exception error) {
                                        AppLogger.w(TAG, "Não foi possível guardar o perfil inicial", error);
                                        callback.onSuccess(volunteerUser);
                                    }
                                }
                        );
                    }

                    @Override
                    public void onError(Exception error) {
                        callback.onError(error);
                    }
                }
        );
    }
}

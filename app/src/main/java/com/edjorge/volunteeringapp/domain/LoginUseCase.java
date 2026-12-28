package com.edjorge.volunteeringapp.domain;

import com.edjorge.volunteeringapp.model.AuthException;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.LoginCredentials;
import com.edjorge.volunteeringapp.repository.AuthRepository;
import com.edjorge.volunteeringapp.repository.ResultCallback;

public final class LoginUseCase {
    private static final String DEFAULT_ERROR_MESSAGE =
            "Não foi possível iniciar sessão. Tenta novamente.";

    private final AuthRepository authRepository;

    public LoginUseCase(AuthRepository authRepository) {
        this.authRepository = authRepository;
    }

    public LoginValidationResult validate(LoginCredentials credentials) {
        return LoginValidator.validate(credentials);
    }

    public void execute(LoginCredentials credentials, ResultCallback<AuthenticatedUser> callback) {
        LoginValidationResult validation = validate(credentials);
        if (!validation.isValid()) {
            callback.onError(new IllegalArgumentException(validation.getFirstError()));
            return;
        }
        authRepository.signIn(credentials.getEmail(), credentials.getPassword(), callback);
    }

    public static String resolveErrorMessage(Exception error) {
        if (error instanceof AuthException && error.getMessage() != null) {
            return error.getMessage();
        }
        return DEFAULT_ERROR_MESSAGE;
    }
}

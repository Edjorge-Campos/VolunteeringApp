package com.example.primeiraapp.domain;

import com.example.primeiraapp.model.AuthException;
import com.example.primeiraapp.model.AuthenticatedUser;
import com.example.primeiraapp.model.LoginCredentials;
import com.example.primeiraapp.repository.AuthRepository;
import com.example.primeiraapp.repository.ResultCallback;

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

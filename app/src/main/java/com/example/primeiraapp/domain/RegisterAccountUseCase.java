package com.example.primeiraapp.domain;

import com.example.primeiraapp.model.AuthenticatedUser;
import com.example.primeiraapp.model.RegisterCredentials;
import com.example.primeiraapp.repository.AuthRepository;
import com.example.primeiraapp.repository.ResultCallback;

public final class RegisterAccountUseCase {
    private final AuthRepository authRepository;

    public RegisterAccountUseCase(AuthRepository authRepository) {
        this.authRepository = authRepository;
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
        authRepository.createUser(credentials.getEmail(), credentials.getPassword(), callback);
    }
}

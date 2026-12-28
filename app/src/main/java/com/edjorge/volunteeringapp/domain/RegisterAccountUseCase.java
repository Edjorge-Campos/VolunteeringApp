package com.edjorge.volunteeringapp.domain;

import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.RegisterCredentials;
import com.edjorge.volunteeringapp.repository.AuthRepository;
import com.edjorge.volunteeringapp.repository.ResultCallback;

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

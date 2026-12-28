package com.edjorge.volunteeringapp.domain;

import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.UserProfile;
import com.edjorge.volunteeringapp.repository.AuthRepository;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.UserRepository;

public final class RegisterUserUseCase {
    private final AuthRepository authRepository;
    private final UserRepository userRepository;

    public RegisterUserUseCase(AuthRepository authRepository, UserRepository userRepository) {
        this.authRepository = authRepository;
        this.userRepository = userRepository;
    }

    public void saveProfile(String displayName, String availability, ResultCallback<Void> callback) {
        String validationError = RegisterValidator.validateProfile(displayName, availability);
        if (validationError != null) {
            callback.onError(new IllegalArgumentException(validationError));
            return;
        }

        AuthenticatedUser user = authRepository.getCurrentUser();
        if (user == null) {
            callback.onError(new IllegalStateException("A sessão expirou. Inicia sessão novamente."));
            return;
        }

        UserProfile profile = new UserProfile(
                user.getUid(),
                user.getEmail(),
                displayName.trim(),
                availability.trim()
        );
        userRepository.saveProfile(profile, callback);
    }
}

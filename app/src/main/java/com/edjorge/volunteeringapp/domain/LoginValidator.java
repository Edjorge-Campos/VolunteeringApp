package com.edjorge.volunteeringapp.domain;

import com.edjorge.volunteeringapp.model.LoginCredentials;

public final class LoginValidator {

    private LoginValidator() {
    }

    public static LoginValidationResult validate(LoginCredentials credentials) {
        String emailError = EmailValidator.isValid(credentials.getEmail())
                ? null
                : "Introduz um email válido.";
        String passwordError = credentials.getPassword().isEmpty()
                ? "Introduz a palavra-passe."
                : null;
        return emailError == null && passwordError == null
                ? LoginValidationResult.valid()
                : LoginValidationResult.invalid(emailError, passwordError);
    }
}

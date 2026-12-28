package com.edjorge.volunteeringapp.domain;

import com.edjorge.volunteeringapp.model.RegisterCredentials;

import java.util.regex.Pattern;

public final class RegisterCredentialsValidator {
    public static final int MAX_NAME_LENGTH = 120;
    public static final int MIN_PASSWORD_LENGTH = 8;
    public static final int MAX_PASSWORD_LENGTH = 128;

    private static final Pattern UPPERCASE_PATTERN = Pattern.compile(".*[A-Z].*");
    private static final Pattern LOWERCASE_PATTERN = Pattern.compile(".*[a-z].*");
    private static final Pattern DIGIT_PATTERN = Pattern.compile(".*\\d.*");

    private RegisterCredentialsValidator() {
    }

    public static RegisterValidationResult validate(RegisterCredentials credentials) {
        String nameError = null;
        if (credentials.getName().isEmpty()) {
            nameError = "Introduz o teu nome.";
        } else if (credentials.getName().length() > MAX_NAME_LENGTH) {
            nameError = "O nome não pode ultrapassar 120 caracteres.";
        }

        String emailError = !EmailValidator.isValid(credentials.getEmail())
                ? "Introduz um email válido."
                : null;
        String passwordError = null;
        String confirmationError = null;

        String password = credentials.getPassword();
        if (password.length() > MAX_PASSWORD_LENGTH) {
            passwordError = "A palavra-passe não pode ultrapassar 128 caracteres.";
        } else if (password.length() < MIN_PASSWORD_LENGTH
                || !UPPERCASE_PATTERN.matcher(password).matches()
                || !LOWERCASE_PATTERN.matcher(password).matches()
                || !DIGIT_PATTERN.matcher(password).matches()) {
            passwordError = "A palavra-passe deve ter pelo menos 8 caracteres, uma maiúscula, uma minúscula e um número.";
        }

        if (!password.equals(credentials.getPasswordConfirmation())) {
            confirmationError = "A confirmação deve ser igual à palavra-passe.";
        }

        return nameError == null
                && emailError == null
                && passwordError == null
                && confirmationError == null
                ? RegisterValidationResult.valid()
                : RegisterValidationResult.invalid(
                        nameError,
                        emailError,
                        passwordError,
                        confirmationError
                );
    }
}

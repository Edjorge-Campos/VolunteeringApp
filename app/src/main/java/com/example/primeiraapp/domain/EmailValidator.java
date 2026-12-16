package com.example.primeiraapp.domain;

import java.util.regex.Pattern;

/**
 * Validador centralizado de endereços de email com limite RFC 5321 (<= 254 caracteres).
 */
public final class EmailValidator {

    public static final int MAX_EMAIL_LENGTH = 254;
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[A-Z0-9._%+-]+@[A-Z0-9.-]+\\.[A-Z]{2,}$",
            Pattern.CASE_INSENSITIVE
    );

    private EmailValidator() {
    }

    public static boolean isValid(String email) {
        if (email == null) {
            return false;
        }
        String trimmed = email.trim();
        return !trimmed.isEmpty()
                && trimmed.length() <= MAX_EMAIL_LENGTH
                && EMAIL_PATTERN.matcher(trimmed).matches();
    }
}

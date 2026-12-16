package com.example.primeiraapp.domain;

import java.util.regex.Pattern;

/**
 * Validação rigorosa de números de contacto telefónico (formato nacional/internacional).
 */
public final class PhoneValidator {

    private static final int MAX_RAW_LENGTH = 30;
    private static final int MIN_DIGITS = 9;
    private static final int MAX_DIGITS = 15;
    private static final Pattern ALLOWED_CHARS_PATTERN = Pattern.compile("^[0-9+()\\-\\s]+$");

    private PhoneValidator() {
    }

    public static String validate(String rawPhone) {
        if (rawPhone == null || rawPhone.trim().isEmpty()) {
            return "Por favor, insira o número.";
        }
        String trimmed = rawPhone.trim();
        if (trimmed.length() > MAX_RAW_LENGTH || !ALLOWED_CHARS_PATTERN.matcher(trimmed).matches()) {
            return "Introduz um número de telemóvel válido (9 a 15 dígitos).";
        }
        String digitsOnly = trimmed.replaceAll("[^0-9]", "");
        if (digitsOnly.length() < MIN_DIGITS || digitsOnly.length() > MAX_DIGITS) {
            return "Introduz um número de telemóvel válido (9 a 15 dígitos).";
        }
        return null;
    }

    public static boolean isValid(String rawPhone) {
        return validate(rawPhone) == null;
    }
}

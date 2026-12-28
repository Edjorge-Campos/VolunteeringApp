package com.edjorge.volunteeringapp.domain;

public final class RegisterValidator {

    private static final int MAX_DISPLAY_NAME_LENGTH = 120;
    private static final int MAX_AVAILABILITY_LENGTH = 1500;

    private RegisterValidator() {
    }

    public static String validateProfile(String displayName, String availability) {
        if (displayName == null || displayName.trim().isEmpty()) {
            return "Introduz o teu nome.";
        }
        if (displayName.trim().length() > MAX_DISPLAY_NAME_LENGTH) {
            return "O nome não pode ultrapassar 120 caracteres.";
        }
        if (availability == null || availability.trim().isEmpty()) {
            return "Seleciona um dia de disponibilidade.";
        }
        if (availability.trim().length() > MAX_AVAILABILITY_LENGTH) {
            return "A disponibilidade excede o limite permitido.";
        }
        return null;
    }
}

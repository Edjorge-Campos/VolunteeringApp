package com.edjorge.volunteeringapp.domain;

public final class WhatsAppPairingValidator {

    private WhatsAppPairingValidator() {
    }

    public static String normalizePhoneForPairing(String rawPhone) {
        if (rawPhone == null || rawPhone.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Insira o número de telemóvel do WhatsApp (ex: 912 345 678)."
            );
        }

        String trimmed = rawPhone.trim();
        if (trimmed.matches(".*[A-Za-z<>].*")) {
            throw new IllegalArgumentException(
                    "Use apenas números (ex: 912 345 678 ou +351 912 345 678)."
            );
        }

        String digits = trimmed.replaceAll("[^0-9]", "");
        if (digits.length() == 9) {
            digits = "351" + digits;
        }
        if (digits.length() < 9 || digits.length() > 15) {
            throw new IllegalArgumentException(
                    "Número inválido. Indique um telemóvel válido (ex: 912 345 678 ou +351 912 345 678)."
            );
        }
        return digits;
    }
}

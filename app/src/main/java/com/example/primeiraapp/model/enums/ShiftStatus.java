package com.example.primeiraapp.model.enums;

import java.util.Locale;

/**
 * Representa o estado operacional de um turno no Firestore, garantindo conversão segura
 * sem quebrar documentos existentes na coleção {@code turnos}.
 */
public enum ShiftStatus {
    OPEN("open", "Disponível", true),
    CANCELLED("cancelled", "Encerrado", false),
    CLOSED("closed", "Encerrado", false);

    private final String firestoreValue;
    private final String displayLabel;
    private final boolean acceptingSignups;

    ShiftStatus(String firestoreValue, String displayLabel, boolean acceptingSignups) {
        this.firestoreValue = firestoreValue;
        this.displayLabel = displayLabel;
        this.acceptingSignups = acceptingSignups;
    }

    public String getFirestoreValue() {
        return firestoreValue;
    }

    public String getDisplayLabel() {
        return displayLabel;
    }

    public boolean isAcceptingSignups() {
        return acceptingSignups;
    }

    public static ShiftStatus fromFirestoreValue(String rawValue) {
        if (rawValue == null) {
            return CLOSED;
        }
        String normalized = rawValue.trim().toLowerCase(Locale.ROOT);
        for (ShiftStatus status : values()) {
            if (status.firestoreValue.equals(normalized)) {
                return status;
            }
        }
        return CLOSED;
    }
}

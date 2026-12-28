package com.example.primeiraapp.model.enums;

import java.util.Locale;

/**
 * Estado da sessão WhatsApp sincronizado pelo serviço {@code whatsapp-bot}.
 */
public enum WhatsAppSessionState {
    WORKING("Ligado"),
    SCAN_QR_CODE("Por ligar"),
    STARTING("A iniciar…"),
    STOPPED("Desligado"),
    FAILED("Erro na sessão"),
    OFFLINE("Servidor desligado"),
    UNKNOWN("Desconhecido");

    private final String badgeLabel;

    WhatsAppSessionState(String badgeLabel) {
        this.badgeLabel = badgeLabel;
    }

    public String getBadgeLabel() {
        return badgeLabel;
    }

    public boolean isConnected() {
        return this == WORKING;
    }

    public static WhatsAppSessionState fromRaw(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return UNKNOWN;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        switch (normalized) {
            case "WORKING":
                return WORKING;
            case "SCAN_QR_CODE":
                return SCAN_QR_CODE;
            case "STARTING":
                return STARTING;
            case "STOPPED":
                return STOPPED;
            case "FAILED":
                return FAILED;
            case "OFFLINE":
                return OFFLINE;
            default:
                return UNKNOWN;
        }
    }
}

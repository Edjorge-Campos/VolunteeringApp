package com.example.primeiraapp.model.enums;

/**
 * Estado de envio automático de mensagens de aniversário no WhatsApp.
 */
public enum BirthdayStatus {
    ACTIVE(true, "Ativo", "Pausar envio", "Envio automático ativado."),
    PAUSED(false, "Pausado", "Ativar envio", "Envio automático pausado.");

    private final boolean active;
    private final String badgeLabel;
    private final String toggleActionLabel;
    private final String feedbackMessage;

    BirthdayStatus(boolean active, String badgeLabel, String toggleActionLabel, String feedbackMessage) {
        this.active = active;
        this.badgeLabel = badgeLabel;
        this.toggleActionLabel = toggleActionLabel;
        this.feedbackMessage = feedbackMessage;
    }

    public boolean isActive() {
        return active;
    }

    public String getBadgeLabel() {
        return badgeLabel;
    }

    public String getToggleActionLabel() {
        return toggleActionLabel;
    }

    public String getFeedbackMessage() {
        return feedbackMessage;
    }

    public BirthdayStatus toggle() {
        return this == ACTIVE ? PAUSED : ACTIVE;
    }

    public static BirthdayStatus fromBoolean(boolean active) {
        return active ? ACTIVE : PAUSED;
    }
}

package com.edjorge.volunteeringapp.model.enums;

public enum ShiftEnrollmentState {
    SUBSCRIBED("✓ Todas as semanas", "Cancelar todas as semanas", false, true),
    SKIPPED_DATE("Ausente neste dia", "Voltar a participar neste dia", true, true),
    AVAILABLE("Disponível", "Inscrever-me todas as semanas", true, false),
    REQUIRES_AUTH("Disponível", "Inicia sessão para te inscreveres", false, false),
    CLOSED("Encerrado", "Turno encerrado", false, false);

    private final String badgeLabel;
    private final String actionLabel;
    private final boolean primaryActionEnabled;
    private final boolean cancellable;

    ShiftEnrollmentState(
            String badgeLabel,
            String actionLabel,
            boolean primaryActionEnabled,
            boolean cancellable
    ) {
        this.badgeLabel = badgeLabel;
        this.actionLabel = actionLabel;
        this.primaryActionEnabled = primaryActionEnabled;
        this.cancellable = cancellable;
    }

    public String getBadgeLabel() {
        return badgeLabel;
    }

    public String getActionLabel() {
        return actionLabel;
    }

    public boolean isPrimaryActionEnabled() {
        return primaryActionEnabled;
    }

    public boolean isCancellable() {
        return cancellable;
    }
}

package com.example.primeiraapp.model;

/**
 * Registo da execução diária automática do envio de parabéns ({@code whatsapp_logs/{YYYY-MM-DD}}).
 */
public final class WhatsAppExecutionLog {

    private final String date;
    private final String status;
    private final int totalMentions;
    private final String detail;

    public WhatsAppExecutionLog(String date, String status, int totalMentions, String detail) {
        this.date = date == null ? "" : date.trim();
        this.status = status == null ? "" : status.trim();
        this.totalMentions = Math.max(0, totalMentions);
        this.detail = detail == null ? "" : detail.trim();
    }

    public String getDate() {
        return date;
    }

    public String getStatus() {
        return status;
    }

    public int getTotalMentions() {
        return totalMentions;
    }

    public String getDetail() {
        return detail;
    }

    public String getFriendlySummary() {
        String label;
        switch (status) {
            case "ENVIADO":
                label = totalMentions == 1
                        ? "Enviado (1 parabéns)"
                        : "Enviado (" + totalMentions + " parabéns)";
                break;
            case "SEM_ANIVERSARIOS":
                label = "Sem aniversariantes";
                break;
            case "SEM_MEMBROS_ATUAIS":
                label = "Aniversariantes fora do grupo";
                break;
            case "FALHOU":
                label = "Falhou";
                break;
            case "RESULTADO_AMBIGUO":
                label = "Resultado incerto; confirma no WhatsApp antes de repetir";
                break;
            default:
                label = status.isEmpty() ? "Sem registo" : status;
                break;
        }
        return date.isEmpty() ? label : date + " · " + label;
    }
}

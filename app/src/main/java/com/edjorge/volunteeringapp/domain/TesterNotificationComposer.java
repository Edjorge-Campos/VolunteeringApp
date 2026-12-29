package com.edjorge.volunteeringapp.domain;

public final class TesterNotificationComposer {

    public static final int MAX_TITLE_LENGTH = 100;
    public static final int MAX_BODY_LENGTH = 380;
    public static final int MAX_WHATSAPP_MESSAGE_LENGTH = 500;

    public enum Preset {
        CUSTOM(
                "Personalizada",
                "Teste VolunteeringApp",
                "Notificação pontual de teste enviada pelo Painel de Tester.",
                true
        ),
        SHIFT_REMINDER(
                "Simular lembrete de turno",
                "Turno de voluntariado em breve (teste)",
                "O teu turno de hoje começa às 19:00.",
                false
        ),
        LOW_ATTENDANCE(
                "Simular alerta 16:00 (< 3 voluntários)",
                "Poucos voluntários hoje (teste)",
                "Turno das 19:00 tem apenas 1 confirmado (mínimo: 3). Se puderes ajudar, inscreve-te na app.",
                true
        );

        private final String label;
        private final String defaultTitle;
        private final String defaultBody;
        private final boolean highPriorityChannel;

        Preset(String label, String defaultTitle, String defaultBody, boolean highPriorityChannel) {
            this.label = label;
            this.defaultTitle = defaultTitle;
            this.defaultBody = defaultBody;
            this.highPriorityChannel = highPriorityChannel;
        }

        public String getLabel() {
            return label;
        }

        public String getDefaultTitle() {
            return defaultTitle;
        }

        public String getDefaultBody() {
            return defaultBody;
        }

        public boolean isHighPriorityChannel() {
            return highPriorityChannel;
        }
    }

    public static final class ValidatedNotification {
        private final boolean sendToPhone;
        private final boolean sendToWhatsApp;
        private final String title;
        private final String body;
        private final String normalizedPhone;
        private final String whatsAppMessage;
        private final boolean highPriorityChannel;

        public ValidatedNotification(
                boolean sendToPhone,
                boolean sendToWhatsApp,
                String title,
                String body,
                String normalizedPhone,
                String whatsAppMessage,
                boolean highPriorityChannel
        ) {
            this.sendToPhone = sendToPhone;
            this.sendToWhatsApp = sendToWhatsApp;
            this.title = title;
            this.body = body;
            this.normalizedPhone = normalizedPhone;
            this.whatsAppMessage = whatsAppMessage;
            this.highPriorityChannel = highPriorityChannel;
        }

        public boolean isSendToPhone() {
            return sendToPhone;
        }

        public boolean isSendToWhatsApp() {
            return sendToWhatsApp;
        }

        public String getTitle() {
            return title;
        }

        public String getBody() {
            return body;
        }

        public String getNormalizedPhone() {
            return normalizedPhone;
        }

        public String getWhatsAppMessage() {
            return whatsAppMessage;
        }

        public boolean isHighPriorityChannel() {
            return highPriorityChannel;
        }
    }

    private TesterNotificationComposer() {
    }

    public static ValidatedNotification validateRequest(
            boolean sendToPhone,
            boolean sendToWhatsApp,
            String rawTitle,
            String rawBody,
            String rawPhone,
            Preset preset
    ) {
        if (!sendToPhone && !sendToWhatsApp) {
            throw new IllegalArgumentException("Seleciona pelo menos um destino (Telemóvel ou WhatsApp).");
        }

        String cleanTitle = rawTitle == null ? "" : rawTitle.trim();
        if (cleanTitle.isEmpty()) {
            throw new IllegalArgumentException("Introduz um título para a notificação.");
        }
        if (cleanTitle.length() > MAX_TITLE_LENGTH) {
            throw new IllegalArgumentException("O título não pode ultrapassar " + MAX_TITLE_LENGTH + " caracteres.");
        }

        String cleanBody = rawBody == null ? "" : rawBody.trim();
        if (cleanBody.isEmpty()) {
            throw new IllegalArgumentException("Introduz uma mensagem para a notificação.");
        }
        if (cleanBody.length() > MAX_BODY_LENGTH) {
            throw new IllegalArgumentException("A mensagem não pode ultrapassar " + MAX_BODY_LENGTH + " caracteres.");
        }

        String normalizedPhone = "";
        String whatsAppMessage = "";
        if (sendToWhatsApp) {
            normalizedPhone = WhatsAppPairingValidator.normalizePhoneForPairing(rawPhone);
            whatsAppMessage = formatWhatsAppMessage(cleanTitle, cleanBody);
        }

        Preset effectivePreset = preset == null ? Preset.CUSTOM : preset;
        return new ValidatedNotification(
                sendToPhone,
                sendToWhatsApp,
                cleanTitle,
                cleanBody,
                normalizedPhone,
                whatsAppMessage,
                effectivePreset.isHighPriorityChannel()
        );
    }

    public static String formatWhatsAppMessage(String title, String body) {
        String combined = "🧪 " + title + "\n" + body;
        if (combined.length() <= MAX_WHATSAPP_MESSAGE_LENGTH) {
            return combined;
        }
        return combined.substring(0, MAX_WHATSAPP_MESSAGE_LENGTH);
    }
}

package org.example.bday_bot_whatsapp.web;

import org.example.bday_bot_whatsapp.service.MensagemProcessadaService;
import org.example.bday_bot_whatsapp.service.WahaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/webhook")
public class WebhookController {

    private static final Logger log = LoggerFactory.getLogger(WebhookController.class);
    private static final Pattern COMANDO_ANIVERSARIO_PATTERN =
            Pattern.compile("(?i)^!(anos|aniversario)(?:\\s|$).*");

    private final MensagemProcessadaService mensagemProcessadaService;
    private final WahaService wahaService;
    private final String webhookSecret;
    private final long maxMessageAgeSeconds;
    private final String expectedSession;

    public WebhookController(
            MensagemProcessadaService mensagemProcessadaService,
            WahaService wahaService,
            @Value("${app.webhook.secret}") String webhookSecret,
            @Value("${app.webhook.max-message-age-seconds:300}") long maxMessageAgeSeconds,
            @Value("${app.waha.session}") String expectedSession
    ) {
        this.mensagemProcessadaService = mensagemProcessadaService;
        this.wahaService = wahaService;
        this.webhookSecret = webhookSecret;
        this.maxMessageAgeSeconds = maxMessageAgeSeconds;
        this.expectedSession = expectedSession;
    }

    @PostMapping
    public Map<String, String> receber(
            @RequestHeader(value = "X-Waha-Webhook-Secret", required = false) String receivedSecret,
            @RequestBody Map<String, Object> event
    ) {
        validarSegredo(receivedSecret);

        if (!"message".equals(stringValue(event.get("event")))) {
            return Map.of("status", "ignored");
        }

        String session = stringValue(event.get("session"));
        if (session != null && !expectedSession.equals(session)) {
            return Map.of("status", "ignored");
        }

        Map<String, Object> payload = asMap(event.get("payload"));
        if (payload == null || Boolean.parseBoolean(stringValue(payload.get("fromMe")))) {
            return Map.of("status", "ignored");
        }

        String configuredGroupId = wahaService.getGroupId();
        if (configuredGroupId == null || configuredGroupId.isBlank() || !configuredGroupId.equals(obterGroupId(payload))) {
            return Map.of("status", "ignored");
        }

        String messageBody = stringValue(payload.get("body"));
        if (messageBody == null || !ehComando(messageBody.trim())) {
            return Map.of("status", "ignored");
        }

        if (!estaDentroDaJanelaRecente(payload.get("timestamp"))) {
            return Map.of("status", "ignored");
        }

        String messageId = stringValue(payload.get("id"));
        String senderId = obterSenderId(payload);
        if (messageId == null || messageId.isBlank() || senderId == null || senderId.isBlank()) {
            log.warn("Webhook de comando ignorado: faltam o ID da mensagem ou o ID do participante.");
            return Map.of("status", "ignored");
        }

        if (!mensagemProcessadaService.tentarReclamar(messageId)) {
            return Map.of("status", "duplicate");
        }

        try {
            processarComando(messageBody.trim());
            mensagemProcessadaService.concluir(messageId, "PROCESSED");
        } catch (RuntimeException exception) {
            mensagemProcessadaService.concluir(messageId, "AMBIGUOUS");
            throw exception;
        }
        return Map.of("status", "processed");
    }

    private void processarComando(String body) {
        if (body.equalsIgnoreCase("!ajuda")) {
            wahaService.enviarMensagem(
                    "🎂 Os aniversários são geridos na VolunteeringApp! " +
                            "Adiciona a data na app e o bot dá os parabéns automaticamente no dia!",
                    List.of()
            );
            return;
        }

        wahaService.enviarMensagem(
                "Os aniversários são geridos na VolunteeringApp 😊 Adiciona ou atualiza a data diretamente na app.",
                List.of()
        );
    }

    private void validarSegredo(String receivedSecret) {
        if (webhookSecret == null
                || webhookSecret.isBlank()
                || receivedSecret == null
                || !MessageDigest.isEqual(
                        webhookSecret.getBytes(StandardCharsets.UTF_8),
                        receivedSecret.getBytes(StandardCharsets.UTF_8)
                )) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Webhook secret inválido");
        }
    }

    private boolean ehComando(String body) {
        String normalized = body.toLowerCase(Locale.ROOT);
        return normalized.equals("!ajuda") || COMANDO_ANIVERSARIO_PATTERN.matcher(body).matches();
    }

    private String obterGroupId(Map<String, Object> payload) {
        String from = stringValue(payload.get("from"));
        if (from != null && from.endsWith("@g.us")) {
            return from;
        }

        String chatId = stringValue(payload.get("chatId"));
        return chatId != null && chatId.endsWith("@g.us") ? chatId : null;
    }

    private String obterSenderId(Map<String, Object> payload) {
        Object participant = payload.get("participant");
        if (participant instanceof Map<?, ?> participantMap) {
            String id = stringValue(participantMap.get("id"));
            if (id != null) {
                return id;
            }
        } else if (participant != null) {
            return participant.toString();
        }

        String author = stringValue(payload.get("author"));
        if (author != null) {
            return author;
        }

        Map<String, Object> data = asMap(payload.get("_data"));
        return data == null ? null : stringValue(data.get("author"));
    }

    private boolean estaDentroDaJanelaRecente(Object timestampValue) {
        Instant timestamp = parseTimestamp(timestampValue);
        if (timestamp == null) {
            return false;
        }

        Instant now = Instant.now();
        Duration age = Duration.between(timestamp, now);
        return !age.isNegative() && age.getSeconds() <= maxMessageAgeSeconds;
    }

    private Instant parseTimestamp(Object value) {
        if (value instanceof Number number) {
            return instantFromNumeric(number.doubleValue());
        }

        if (value instanceof String text) {
            try {
                return instantFromNumeric(Double.parseDouble(text));
            } catch (NumberFormatException exception) {
                try {
                    return Instant.parse(text);
                } catch (DateTimeException ignored) {
                    return null;
                }
            }
        }
        return null;
    }

    private Instant instantFromNumeric(double raw) {
        if (!Double.isFinite(raw) || raw < 0) {
            return null;
        }
        long timestamp = (long) raw;
        if (timestamp > 100_000_000_000L) {
            timestamp /= 1000;
        }
        try {
            return Instant.ofEpochSecond(timestamp);
        } catch (DateTimeException exception) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object value) {
        return value instanceof Map<?, ?> ? (Map<String, Object>) value : null;
    }

    private String stringValue(Object value) {
        return value == null ? null : value.toString();
    }
}

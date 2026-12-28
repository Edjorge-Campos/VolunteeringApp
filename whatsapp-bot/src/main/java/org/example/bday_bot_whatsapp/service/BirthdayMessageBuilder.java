package org.example.bday_bot_whatsapp.service;

import org.example.bday_bot_whatsapp.model.Aniversariante;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

final class BirthdayMessageBuilder {

    private static final long MAX_BIRTHDAY_LID_RESOLUTION_NANOS = TimeUnit.SECONDS.toNanos(60);

    @FunctionalInterface
    interface LidMentionResolver {
        String resolve(String whatsappId, long deadlineNanos);
    }

    private BirthdayMessageBuilder() {
    }

    static WahaService.BirthdayMessage build(
            List<Aniversariante> aniversariantes,
            Set<String> participantes,
            LidMentionResolver mentionResolver
    ) {
        Map<String, String> resolvedPhoneCache = new HashMap<>();
        long resolutionDeadline = System.nanoTime() + MAX_BIRTHDAY_LID_RESOLUTION_NANOS;
        List<Aniversariante> membrosAtuais = aniversariantes.stream()
                .filter(aniversariante -> pertenceAoGrupo(
                        aniversariante.getWhatsappId(),
                        participantes,
                        resolvedPhoneCache,
                        resolutionDeadline,
                        mentionResolver
                ))
                .toList();

        if (membrosAtuais.isEmpty()) {
            return new WahaService.BirthdayMessage("", List.of());
        }

        StringBuilder texto = new StringBuilder("🎉 Hoje é dia de festa! 🎂\n");
        List<String> mentions = new ArrayList<>();

        for (Aniversariante aniversariante : membrosAtuais) {
            String mentionId = mentionResolver.resolve(aniversariante.getWhatsappId(), Long.MAX_VALUE);
            int separator = mentionId.lastIndexOf('@');
            String mentionText = separator >= 0 ? mentionId.substring(0, separator) : mentionId;

            texto.append("@")
                    .append(mentionText)
                    .append(" — Feliz aniversário, ")
                    .append(aniversariante.getNome())
                    .append("! 🎂\n");
            mentions.add(mentionId);
        }

        return new WahaService.BirthdayMessage(texto.toString().trim(), List.copyOf(mentions));
    }

    private static boolean pertenceAoGrupo(
            String whatsappId,
            Set<String> participantes,
            Map<String, String> resolvedPhoneCache,
            long resolutionDeadline,
            LidMentionResolver mentionResolver
    ) {
        if (whatsappId == null || whatsappId.isBlank()) {
            return false;
        }
        String normalizedTarget = WahaPayloadParser.normalizarIdBasico(whatsappId);
        for (String participantId : participantes) {
            if (WahaPayloadParser.normalizarIdBasico(participantId).equalsIgnoreCase(normalizedTarget)) {
                return true;
            }
        }

        if (!normalizedTarget.endsWith("@c.us")) {
            return false;
        }

        for (String participantId : participantes) {
            if (System.nanoTime() >= resolutionDeadline) {
                throw new IllegalStateException(
                        "A resolução dos participantes WhatsApp excedeu o limite de tempo; tente novamente."
                );
            }
            if (!participantId.endsWith("@lid")) {
                continue;
            }
            String resolved = resolvedPhoneCache.computeIfAbsent(participantId, lid -> {
                try {
                    return WahaPayloadParser.normalizarIdBasico(mentionResolver.resolve(lid, resolutionDeadline));
                } catch (RuntimeException ignored) {
                    if (System.nanoTime() >= resolutionDeadline) {
                        throw new IllegalStateException(
                                "A resolução dos participantes WhatsApp excedeu o limite de tempo; tente novamente."
                        );
                    }
                    return "";
                }
            });
            if (resolved.equalsIgnoreCase(normalizedTarget)) {
                return true;
            }
        }
        return false;
    }
}

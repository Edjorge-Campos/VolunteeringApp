package org.example.bday_bot_whatsapp.service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

final class WahaPayloadParser {

    private static final int MAX_GROUPS = 100;
    private static final int MAX_MEMBERS = 200;

    private WahaPayloadParser() {
    }

    static List<WahaService.WhatsAppGroup> parseGroupsResponse(List<Map<String, Object>> rawGroups) {
        if (rawGroups == null || rawGroups.isEmpty()) {
            return List.of();
        }
        Map<String, WahaService.WhatsAppGroup> deduped = new LinkedHashMap<>();
        for (Map<String, Object> group : rawGroups) {
            String id = extractJid(group.get("id"));
            if (id == null || !id.endsWith("@g.us") || deduped.containsKey(id)) {
                continue;
            }
            Map<String, Object> metadata = asMap(group.get("groupMetadata"));
            String metadataSubject = metadata == null ? null : stringValue(metadata.get("subject"));
            String name = firstNonBlank(
                    stringValue(group.get("subject")),
                    stringValue(group.get("name")),
                    metadataSubject,
                    id
            );
            deduped.put(id, new WahaService.WhatsAppGroup(id, name));
        }
        return deduped.values().stream()
                .sorted(Comparator.comparing(WahaService.WhatsAppGroup::name, String.CASE_INSENSITIVE_ORDER))
                .limit(MAX_GROUPS)
                .toList();
    }

    static List<WahaService.GroupMember> parseDetailedParticipants(
            List<Map<String, Object>> participants,
            Map<String, String> contactsDirectory,
            Function<String, String> lidResolver
    ) {
        if (participants == null || participants.isEmpty()) {
            return List.of();
        }

        Map<String, WahaService.GroupMember> deduped = new LinkedHashMap<>();
        for (Map<String, Object> participant : participants) {
            String role = stringValue(participant.get("role"));
            if ("left".equalsIgnoreCase(role)) {
                continue;
            }

            String id = extractJid(participant.get("id"));
            if (id == null || id.isBlank()) {
                continue;
            }

            String pn = extractJid(participant.get("pn"));
            if (pn == null || pn.isBlank()) {
                pn = extractJid(participant.get("phoneNumber"));
            }
            if ((pn == null || pn.isBlank()) && id.endsWith("@lid")) {
                try {
                    pn = lidResolver.apply(id);
                } catch (RuntimeException ignored) {
                    pn = null;
                }
            }

            String normalizedPn = (pn != null && !pn.isBlank()) ? normalizarIdBasico(pn) : "";
            String normalizedId = normalizarIdBasico(id);
            String resolvedWhatsappId = !normalizedPn.isBlank() ? normalizedPn : normalizedId;

            if (resolvedWhatsappId.isBlank() || deduped.containsKey(resolvedWhatsappId)) {
                continue;
            }

            String phone = extrairDigitosTelefone(resolvedWhatsappId);
            String displayName = firstNonBlank(
                    stringValue(participant.get("pushName")),
                    stringValue(participant.get("name")),
                    stringValue(participant.get("notify")),
                    contactsDirectory.get(resolvedWhatsappId),
                    contactsDirectory.get(normalizedId),
                    phone.isBlank() ? null : ("+" + phone),
                    resolvedWhatsappId
            );

            deduped.put(resolvedWhatsappId, new WahaService.GroupMember(resolvedWhatsappId, displayName, phone));
        }

        return deduped.values().stream()
                .sorted(Comparator.comparing(WahaService.GroupMember::displayName, String.CASE_INSENSITIVE_ORDER))
                .limit(MAX_MEMBERS)
                .toList();
    }

    static Map<String, String> parseContactsDirectory(List<Map<String, Object>> contacts) {
        Map<String, String> directory = new HashMap<>();
        if (contacts == null) {
            return directory;
        }
        for (Map<String, Object> contact : contacts) {
            String jid = extractJid(contact.get("id"));
            if (jid == null || jid.isBlank()) {
                continue;
            }
            String bestName = firstNonBlank(
                    stringValue(contact.get("name")),
                    stringValue(contact.get("pushname")),
                    stringValue(contact.get("pushName"))
            );
            if (!bestName.isBlank()) {
                directory.putIfAbsent(normalizarIdBasico(jid), bestName);
            }
        }
        return directory;
    }

    static String normalizarIdBasico(String id) {
        return id.endsWith("@s.whatsapp.net")
                ? id.replace("@s.whatsapp.net", "@c.us")
                : id;
    }

    static String extractJid(Object raw) {
        if (raw == null) {
            return null;
        }
        if (raw instanceof String text) {
            String trimmed = text.trim();
            return trimmed.isEmpty() ? null : trimmed;
        }
        if (raw instanceof Map<?, ?> map) {
            String serialized = stringValue(map.get("_serialized"));
            if (serialized != null && !serialized.isBlank()) {
                return serialized.trim();
            }
            String user = stringValue(map.get("user"));
            String server = stringValue(map.get("server"));
            if (user != null && !user.isBlank() && server != null && !server.isBlank()) {
                return user.trim() + "@" + server.trim();
            }
        }
        return null;
    }

    static String normalizarTelefoneParaEmparelhamento(String rawPhone) {
        if (rawPhone == null || rawPhone.isBlank()) {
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

    static String limparBase64Qr(String rawQr) {
        if (rawQr == null || rawQr.isBlank()) {
            return "";
        }
        String trimmed = rawQr.trim();
        int commaIndex = trimmed.indexOf(',');
        if (trimmed.startsWith("data:") && commaIndex >= 0) {
            return trimmed.substring(commaIndex + 1).trim();
        }
        return trimmed;
    }

    static String extrairDigitosTelefone(String whatsappId) {
        if (whatsappId == null || !whatsappId.endsWith("@c.us")) {
            return "";
        }
        String prefix = whatsappId.substring(0, whatsappId.indexOf('@'));
        String digits = prefix.replaceAll("[^0-9]", "");
        return digits.length() >= 9 && digits.length() <= 15 ? digits : "";
    }

    static String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isBlank()) {
                return candidate.trim();
            }
        }
        return "";
    }

    static String nonNull(String value) {
        return value == null ? "" : value.trim();
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> asMap(Object value) {
        return value instanceof Map<?, ?> ? (Map<String, Object>) value : null;
    }

    static String stringValue(Object value) {
        return value == null ? null : value.toString();
    }
}

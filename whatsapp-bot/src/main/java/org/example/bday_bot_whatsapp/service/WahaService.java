package org.example.bday_bot_whatsapp.service;

import org.example.bday_bot_whatsapp.model.Aniversariante;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;

@Service
public class WahaService {

    private static final int MAX_GROUPS = 100;
    private static final int MAX_MEMBERS = 200;
    private static final long MAX_BIRTHDAY_LID_RESOLUTION_NANOS = TimeUnit.SECONDS.toNanos(60);

    private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST_OF_MAPS_TYPE =
            new ParameterizedTypeReference<>() {
            };
    private static final ParameterizedTypeReference<Map<String, Object>> MAP_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient restClient;
    private final String session;
    private final String defaultGroupId;
    private volatile String activeGroupId;
    private final ConcurrentMap<String, CachedPhoneMapping> resolvedLidCache = new ConcurrentHashMap<>();

    public WahaService(
            @Value("${app.waha.base-url}") String baseUrl,
            @Value("${app.waha.api-key}") String apiKey,
            @Value("${app.waha.session}") String session,
            @Value("${app.waha.group-id:}") String groupId,
            CloseableHttpClient httpClient
    ) {
        HttpComponentsClientHttpRequestFactory requestFactory =
                new HttpComponentsClientHttpRequestFactory(httpClient);
        this.restClient = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.ACCEPT, "application/json")
                .defaultHeader("X-Api-Key", apiKey)
                .build();
        this.session = session;
        this.defaultGroupId = groupId == null ? "" : groupId.trim();
        this.activeGroupId = this.defaultGroupId;
    }

    public String getGroupId() {
        return activeGroupId;
    }

    public void setActiveGroupId(String groupId) {
        String previousGroupId = this.activeGroupId;
        if (groupId == null || groupId.isBlank()) {
            this.activeGroupId = this.defaultGroupId;
        } else {
            this.activeGroupId = groupId.trim();
        }
        if (!Objects.equals(previousGroupId, this.activeGroupId)) {
            resolvedLidCache.clear();
        }
    }

    private String requireActiveGroupId() {
        String current = this.activeGroupId;
        if (current == null || current.isBlank()) {
            throw new IllegalStateException(
                    "Nenhum grupo WhatsApp configurado. Selecione o grupo na VolunteeringApp."
            );
        }
        return current;
    }

    public SessionInfo obterEstadoSessao() {
        try {
            Map<String, Object> body = restClient.get()
                    .uri("/api/sessions/{session}", session)
                    .retrieve()
                    .body(MAP_TYPE);

            if (body == null) {
                return new SessionInfo("UNKNOWN", "", "");
            }

            String rawStatus = stringValue(body.get("status"));
            String status = (rawStatus == null || rawStatus.isBlank())
                    ? "UNKNOWN"
                    : rawStatus.trim().toUpperCase(Locale.ROOT);

            Map<String, Object> me = asMap(body.get("me"));
            String meId = me == null ? "" : nonNull(extractJid(me.get("id")));
            String mePushName = me == null ? "" : nonNull(stringValue(me.get("pushName")));
            return new SessionInfo(status, meId, mePushName);
        } catch (HttpClientErrorException.NotFound ignored) {
            return new SessionInfo("STOPPED", "", "");
        }
    }

    public void garantirSessaoIniciada() {
        SessionInfo current = obterEstadoSessao();
        if ("WORKING".equals(current.status())
                || "SCAN_QR_CODE".equals(current.status())
                || "STARTING".equals(current.status())) {
            return;
        }
        if ("FAILED".equals(current.status())) {
            reiniciarSessao();
            return;
        }

        try {
            restClient.post()
                    .uri("/api/sessions")
                    .header(HttpHeaders.CONTENT_TYPE, "application/json")
                    .body(Map.of("name", session, "start", true))
                    .retrieve()
                    .toBodilessEntity();
            return;
        } catch (HttpClientErrorException exception) {
            int code = exception.getStatusCode().value();
            if (code != HttpStatus.CONFLICT.value() && code != 422) {
                throw exception;
            }
        }

        try {
            restClient.post()
                    .uri("/api/sessions/{session}/start", session)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException exception) {
            int code = exception.getStatusCode().value();
            if (code != HttpStatus.CONFLICT.value() && code != 422) {
                throw exception;
            }
        }

        if ("FAILED".equals(obterEstadoSessao().status())) {
            reiniciarSessao();
        }
    }

    public void reiniciarSessao() {
        restClient.post()
                .uri("/api/sessions/{session}/restart", session)
                .retrieve()
                .toBodilessEntity();
    }

    public void terminarSessao() {
        try {
            restClient.post()
                    .uri("/api/sessions/{session}/logout", session)
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException exception) {
            int code = exception.getStatusCode().value();
            if (code != HttpStatus.NOT_FOUND.value() && code != HttpStatus.UNPROCESSABLE_ENTITY.value()) {
                throw exception;
            }
        }
        garantirSessaoIniciada();
    }

    public String obterQrCodeBase64() {
        try {
            Map<String, Object> body = restClient.get()
                    .uri("/api/{session}/auth/qr", session)
                    .header(HttpHeaders.ACCEPT, "application/json")
                    .retrieve()
                    .body(MAP_TYPE);

            if (body == null) {
                return "";
            }
            String data = stringValue(body.get("data"));
            return limparBase64Qr(data);
        } catch (HttpClientErrorException exception) {
            int code = exception.getStatusCode().value();
            if (code == HttpStatus.NOT_FOUND.value() || code == HttpStatus.UNPROCESSABLE_ENTITY.value()) {
                return "";
            }
            throw exception;
        }
    }

    public String pedirCodigoEmparelhamento(String rawPhone) {
        String digits = normalizarTelefoneParaEmparelhamento(rawPhone);
        RuntimeException lastError = null;
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                Map<String, Object> response = restClient.post()
                        .uri("/api/{session}/auth/request-code", session)
                        .header(HttpHeaders.CONTENT_TYPE, "application/json")
                        .body(Map.of("phoneNumber", digits))
                        .retrieve()
                        .body(MAP_TYPE);

                String code = response == null ? null : stringValue(response.get("code"));
                if (code != null && !code.isBlank()) {
                    return code.trim();
                }
            } catch (RuntimeException exception) {
                lastError = exception;
                if (attempt == 1) {
                    try {
                        Thread.sleep(2000L);
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
        throw new IllegalStateException(
                "Não foi possível gerar o código agora. Aguarde alguns segundos e tente novamente, ou use a opção Ler QR Code.",
                lastError
        );
    }

    public List<WhatsAppGroup> listarGrupos() {
        List<Map<String, Object>> rawGroups;
        try {
            rawGroups = restClient.get()
                    .uri("/api/{session}/groups?exclude=participants", session)
                    .retrieve()
                    .body(LIST_OF_MAPS_TYPE);
        } catch (HttpClientErrorException.BadRequest ignored) {
            rawGroups = restClient.get()
                    .uri("/api/{session}/groups", session)
                    .retrieve()
                    .body(LIST_OF_MAPS_TYPE);
        }
        return parseGroupsResponse(rawGroups);
    }

    public List<GroupMember> listarParticipantesDetalhados(String targetGroupId) {
        if (targetGroupId == null || targetGroupId.isBlank()) {
            return List.of();
        }
        String trimmedGroupId = targetGroupId.trim();

        List<Map<String, Object>> participants;
        try {
            participants = restClient.get()
                    .uri("/api/{session}/groups/{groupId}/participants/v2", session, trimmedGroupId)
                    .retrieve()
                    .body(LIST_OF_MAPS_TYPE);
        } catch (HttpClientErrorException.NotFound ignored) {
            participants = restClient.get()
                    .uri("/api/{session}/groups/{groupId}/participants", session, trimmedGroupId)
                    .retrieve()
                    .body(LIST_OF_MAPS_TYPE);
        }

        if (participants == null || participants.isEmpty()) {
            return List.of();
        }

        Map<String, String> contactsDirectory = carregarDiretorioContactos();
        Map<String, GroupMember> deduped = new LinkedHashMap<>();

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
                    pn = resolverIdDeMencao(id);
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

            deduped.put(resolvedWhatsappId, new GroupMember(resolvedWhatsappId, displayName, phone));
        }

        return deduped.values().stream()
                .sorted(Comparator.comparing(GroupMember::displayName, String.CASE_INSENSITIVE_ORDER))
                .limit(MAX_MEMBERS)
                .toList();
    }

    public void enviarMensagemDeTeste() {
        enviarMensagem(
                "✅ Ligação confirmada! A VolunteeringApp está ligada a este grupo e enviará os parabéns automaticamente às 08:00. 🎂",
                List.of()
        );
    }

    public Set<String> obterIdsDosParticipantesAtuais() {
        String targetGroupId = requireActiveGroupId();
        List<Map<String, Object>> participants = restClient.get()
                .uri("/api/{session}/groups/{groupId}/participants/v2", session, targetGroupId)
                .retrieve()
                .body(LIST_OF_MAPS_TYPE);

        Objects.requireNonNull(participants, "WAHA devolveu uma lista de participantes nula");

        Set<String> ids = new HashSet<>();
        for (Map<String, Object> participant : participants) {
            String id = extractJid(participant.get("id"));
            String role = stringValue(participant.get("role"));

            if (id != null && !id.isBlank() && !"left".equalsIgnoreCase(role)) {
                ids.add(id);
            }
        }
        return ids;
    }

    public void enviarMensagem(String texto, List<String> mentions) {
        String targetGroupId = requireActiveGroupId();
        Map<String, Object> request = Map.of(
                "session", session,
                "chatId", targetGroupId,
                "text", texto,
                "mentions", new ArrayList<>(mentions)
        );

        restClient.post()
                .uri("/api/sendText")
                .header(HttpHeaders.CONTENT_TYPE, "application/json")
                .body(request)
                .retrieve()
                .toBodilessEntity();
    }

    public BirthdayMessage criarMensagemDeParabens(
            List<Aniversariante> aniversariantes,
            Set<String> participantes
    ) {
        Map<String, String> resolvedPhoneCache = new java.util.HashMap<>();
        long resolutionDeadline = System.nanoTime() + MAX_BIRTHDAY_LID_RESOLUTION_NANOS;
        List<Aniversariante> membrosAtuais = aniversariantes.stream()
                .filter(aniversariante -> pertenceAoGrupo(
                        aniversariante.getWhatsappId(),
                        participantes,
                        resolvedPhoneCache,
                        resolutionDeadline
                ))
                .toList();

        if (membrosAtuais.isEmpty()) {
            return new BirthdayMessage("", List.of());
        }

        StringBuilder texto = new StringBuilder("🎉 Hoje é dia de festa! 🎂\n");
        List<String> mentions = new ArrayList<>();

        for (Aniversariante aniversariante : membrosAtuais) {
            String mentionId = resolverIdDeMencao(aniversariante.getWhatsappId());
            int separator = mentionId.lastIndexOf('@');
            String mentionText = separator >= 0 ? mentionId.substring(0, separator) : mentionId;

            texto.append("@")
                    .append(mentionText)
                    .append(" — Feliz aniversário, ")
                    .append(aniversariante.getNome())
                    .append("! 🎂\n");
            mentions.add(mentionId);
        }

        return new BirthdayMessage(texto.toString().trim(), List.copyOf(mentions));
    }

    private boolean pertenceAoGrupo(
            String whatsappId,
            Set<String> participantes,
            Map<String, String> resolvedPhoneCache,
            long resolutionDeadline
    ) {
        if (whatsappId == null || whatsappId.isBlank()) {
            return false;
        }
        String normalizedTarget = normalizarIdBasico(whatsappId);
        for (String participantId : participantes) {
            if (normalizarIdBasico(participantId).equalsIgnoreCase(normalizedTarget)) {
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
                    return normalizarIdBasico(resolverIdDeMencao(lid, resolutionDeadline));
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

    private String normalizarIdBasico(String id) {
        return id.endsWith("@s.whatsapp.net")
                ? id.replace("@s.whatsapp.net", "@c.us")
                : id;
    }

    private String resolverIdDeMencao(String whatsappId) {
        return resolverIdDeMencao(whatsappId, Long.MAX_VALUE);
    }

    private String resolverIdDeMencao(String whatsappId, long deadlineNanos) {
        if (!whatsappId.endsWith("@lid")) {
            return whatsappId.endsWith("@s.whatsapp.net")
                    ? whatsappId.replace("@s.whatsapp.net", "@c.us")
                    : whatsappId;
        }

        CachedPhoneMapping cached = resolvedLidCache.get(whatsappId);
        long now = System.currentTimeMillis();
        if (cached != null && cached.expiresAtMillis() > now) {
            return cached.phoneId();
        }
        if (cached != null) {
            resolvedLidCache.remove(whatsappId, cached);
        }
        if (System.nanoTime() >= deadlineNanos) {
            throw new IllegalStateException(
                    "A resolução dos participantes WhatsApp excedeu o limite de tempo; tente novamente."
            );
        }

        Map<String, Object> response = restClient.get()
                .uri("/api/{session}/lids/{lid}", session, whatsappId)
                .retrieve()
                .body(new ParameterizedTypeReference<>() {
                });

        String phoneId = response == null ? null : stringValue(response.get("pn"));
        if (phoneId == null || phoneId.isBlank()) {
            throw new IllegalStateException(
                    "WAHA não conseguiu resolver o LID " + whatsappId +
                            " para um número de telefone; confirme o mapeamento em GET /api/" +
                            session + "/lids."
            );
        }
        resolvedLidCache.put(whatsappId, new CachedPhoneMapping(phoneId, now + 3_600_000L));
        if (resolvedLidCache.size() > 10_000) {
            resolvedLidCache.entrySet().removeIf(entry -> entry.getValue().expiresAtMillis() <= now);
        }
        return phoneId;
    }

    private Map<String, String> carregarDiretorioContactos() {
        Map<String, String> directory = new HashMap<>();
        try {
            List<Map<String, Object>> contacts = restClient.get()
                    .uri("/api/contacts/all?session={session}", session)
                    .retrieve()
                    .body(LIST_OF_MAPS_TYPE);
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
        } catch (RuntimeException ignored) {
            // Melhor esforço: falha ao listar contactos não impede mostrar os participantes do grupo.
        }
        return directory;
    }

    static List<WhatsAppGroup> parseGroupsResponse(List<Map<String, Object>> rawGroups) {
        if (rawGroups == null || rawGroups.isEmpty()) {
            return List.of();
        }
        Map<String, WhatsAppGroup> deduped = new LinkedHashMap<>();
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
            deduped.put(id, new WhatsAppGroup(id, name));
        }
        return deduped.values().stream()
                .sorted(Comparator.comparing(WhatsAppGroup::name, String.CASE_INSENSITIVE_ORDER))
                .limit(MAX_GROUPS)
                .toList();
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

    private static String extrairDigitosTelefone(String whatsappId) {
        if (whatsappId == null || !whatsappId.endsWith("@c.us")) {
            return "";
        }
        String prefix = whatsappId.substring(0, whatsappId.indexOf('@'));
        String digits = prefix.replaceAll("[^0-9]", "");
        return digits.length() >= 9 && digits.length() <= 15 ? digits : "";
    }

    private static String firstNonBlank(String... candidates) {
        for (String candidate : candidates) {
            if (candidate != null && !candidate.isBlank()) {
                return candidate.trim();
            }
        }
        return "";
    }

    private static String nonNull(String value) {
        return value == null ? "" : value.trim();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        return value instanceof Map<?, ?> ? (Map<String, Object>) value : null;
    }

    private static String stringValue(Object value) {
        return value == null ? null : value.toString();
    }

    public record BirthdayMessage(String text, List<String> mentions) {
    }

    public record SessionInfo(String status, String meId, String mePushName) {
    }

    public record WhatsAppGroup(String id, String name) {
    }

    public record GroupMember(String whatsappId, String displayName, String phone) {
    }

    private record CachedPhoneMapping(String phoneId, long expiresAtMillis) {
    }
}

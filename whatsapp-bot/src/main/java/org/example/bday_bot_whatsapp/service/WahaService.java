package org.example.bday_bot_whatsapp.service;

import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.example.bday_bot_whatsapp.model.Aniversariante;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

@Service
public class WahaService {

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

            String rawStatus = WahaPayloadParser.stringValue(body.get("status"));
            String status = (rawStatus == null || rawStatus.isBlank())
                    ? "UNKNOWN"
                    : rawStatus.trim().toUpperCase(Locale.ROOT);

            Map<String, Object> me = WahaPayloadParser.asMap(body.get("me"));
            String meId = me == null ? "" : WahaPayloadParser.nonNull(WahaPayloadParser.extractJid(me.get("id")));
            String mePushName = me == null ? "" : WahaPayloadParser.nonNull(WahaPayloadParser.stringValue(me.get("pushName")));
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
            String data = WahaPayloadParser.stringValue(body.get("data"));
            return WahaPayloadParser.limparBase64Qr(data);
        } catch (HttpClientErrorException exception) {
            int code = exception.getStatusCode().value();
            if (code == HttpStatus.NOT_FOUND.value() || code == HttpStatus.UNPROCESSABLE_ENTITY.value()) {
                return "";
            }
            throw exception;
        }
    }

    public String pedirCodigoEmparelhamento(String rawPhone) {
        String digits = WahaPayloadParser.normalizarTelefoneParaEmparelhamento(rawPhone);
        RuntimeException lastError = null;
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                Map<String, Object> response = restClient.post()
                        .uri("/api/{session}/auth/request-code", session)
                        .header(HttpHeaders.CONTENT_TYPE, "application/json")
                        .body(Map.of("phoneNumber", digits))
                        .retrieve()
                        .body(MAP_TYPE);

                String code = response == null ? null : WahaPayloadParser.stringValue(response.get("code"));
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
        return WahaPayloadParser.parseGroupsResponse(rawGroups);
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
        return WahaPayloadParser.parseDetailedParticipants(
                participants,
                carregarDiretorioContactos(),
                this::resolverIdDeMencao
        );
    }

    public void enviarMensagemDeTeste() {
        enviarMensagem(
                "✅ Ligação confirmada! A VolunteeringApp está ligada a este grupo e enviará os parabéns automaticamente às 08:00. 🎂",
                List.of()
        );
    }

    public void enviarMensagemDireta(String rawPhone, String texto) {
        String digits = WahaPayloadParser.normalizarTelefoneParaEmparelhamento(rawPhone);
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException("Indique a mensagem de teste a enviar.");
        }
        String cleanText = texto.trim();
        if (cleanText.length() > 500) {
            throw new IllegalArgumentException("A mensagem não pode ultrapassar 500 caracteres.");
        }
        Map<String, Object> request = Map.of(
                "session", session,
                "chatId", digits + "@c.us",
                "text", cleanText
        );

        restClient.post()
                .uri("/api/sendText")
                .header(HttpHeaders.CONTENT_TYPE, "application/json")
                .body(request)
                .retrieve()
                .toBodilessEntity();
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
            String id = WahaPayloadParser.extractJid(participant.get("id"));
            String role = WahaPayloadParser.stringValue(participant.get("role"));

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
        return BirthdayMessageBuilder.build(aniversariantes, participantes, this::resolverIdDeMencao);
    }

    private String resolverIdDeMencao(String whatsappId) {
        return resolverIdDeMencao(whatsappId, Long.MAX_VALUE);
    }

    private String resolverIdDeMencao(String whatsappId, long deadlineNanos) {
        if (!whatsappId.endsWith("@lid")) {
            return WahaPayloadParser.normalizarIdBasico(whatsappId);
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
                .body(MAP_TYPE);

        String phoneId = response == null ? null : WahaPayloadParser.stringValue(response.get("pn"));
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
        try {
            List<Map<String, Object>> contacts = restClient.get()
                    .uri("/api/contacts/all?session={session}", session)
                    .retrieve()
                    .body(LIST_OF_MAPS_TYPE);
            return WahaPayloadParser.parseContactsDirectory(contacts);
        } catch (RuntimeException ignored) {
            return Map.of();
        }
    }

    static List<WhatsAppGroup> parseGroupsResponse(List<Map<String, Object>> rawGroups) {
        return WahaPayloadParser.parseGroupsResponse(rawGroups);
    }

    static String extractJid(Object raw) {
        return WahaPayloadParser.extractJid(raw);
    }

    static String normalizarTelefoneParaEmparelhamento(String rawPhone) {
        return WahaPayloadParser.normalizarTelefoneParaEmparelhamento(rawPhone);
    }

    static String limparBase64Qr(String rawQr) {
        return WahaPayloadParser.limparBase64Qr(rawQr);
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

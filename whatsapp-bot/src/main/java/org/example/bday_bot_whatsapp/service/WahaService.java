package org.example.bday_bot_whatsapp.service;

import org.example.bday_bot_whatsapp.model.Aniversariante;
import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class WahaService {

    private static final ParameterizedTypeReference<List<Map<String, Object>>> PARTICIPANTS_TYPE =
            new ParameterizedTypeReference<>() {
            };

    private final RestClient restClient;
    private final String session;
    private final String groupId;

    public WahaService(
            @Value("${app.waha.base-url}") String baseUrl,
            @Value("${app.waha.api-key}") String apiKey,
            @Value("${app.waha.session}") String session,
            @Value("${app.waha.group-id}") String groupId,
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
        this.groupId = groupId;
    }

    public String getGroupId() {
        return groupId;
    }

    public Set<String> obterIdsDosParticipantesAtuais() {
        List<Map<String, Object>> participants = restClient.get()
                .uri("/api/{session}/groups/{groupId}/participants/v2", session, groupId)
                .retrieve()
                .body(PARTICIPANTS_TYPE);

        Objects.requireNonNull(participants, "WAHA devolveu uma lista de participantes nula");

        Set<String> ids = new HashSet<>();
        for (Map<String, Object> participant : participants) {
            String id = stringValue(participant.get("id"));
            String role = stringValue(participant.get("role"));

            if (id != null && !id.isBlank() && !"left".equalsIgnoreCase(role)) {
                ids.add(id);
            }
        }
        return ids;
    }

    public void enviarMensagem(String texto, List<String> mentions) {
        Map<String, Object> request = Map.of(
                "session", session,
                "chatId", groupId,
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
        List<Aniversariante> membrosAtuais = aniversariantes.stream()
                .filter(aniversariante -> pertenceAoGrupo(aniversariante.getWhatsappId(), participantes, resolvedPhoneCache))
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
            Map<String, String> resolvedPhoneCache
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
            if (!participantId.endsWith("@lid")) {
                continue;
            }
            String resolved = resolvedPhoneCache.computeIfAbsent(participantId, lid -> {
                try {
                    return normalizarIdBasico(resolverIdDeMencao(lid));
                } catch (RuntimeException ignored) {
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
        if (!whatsappId.endsWith("@lid")) {
            return whatsappId.endsWith("@s.whatsapp.net")
                    ? whatsappId.replace("@s.whatsapp.net", "@c.us")
                    : whatsappId;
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
        return phoneId;
    }

    private String stringValue(Object value) {
        return value == null ? null : value.toString();
    }

    public record BirthdayMessage(String text, List<String> mentions) {
    }
}

package org.example.bday_bot_whatsapp.web;

import org.example.bday_bot_whatsapp.service.MensagemProcessadaService;
import org.example.bday_bot_whatsapp.service.WahaService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WebhookControllerTest {

    private static final String SECRET = "test-secret";
    private static final String GROUP_ID = "123456@g.us";
    private static final String SENDER_ID = "351912345678@c.us";

    private MensagemProcessadaService mensagemProcessadaService;
    private WahaService wahaService;
    private WebhookController controller;

    @BeforeEach
    void setUp() {
        mensagemProcessadaService = mock(MensagemProcessadaService.class);
        wahaService = mock(WahaService.class);
        when(wahaService.getGroupId()).thenReturn(GROUP_ID);
        when(mensagemProcessadaService.tentarReclamar("message-1")).thenReturn(true);
        controller = new WebhookController(
                mensagemProcessadaService,
                wahaService,
                SECRET,
                300,
                "default"
        );
    }

    @Test
    void comandoAnosDirecionaParaGestaoNaApp() {
        Map<String, String> response = controller.receber(SECRET, event("!anos 25/04"));

        assertEquals("processed", response.get("status"));
        verify(wahaService).enviarMensagem(
                "Os aniversários são geridos na VolunteeringApp 😊 Adiciona ou atualiza a data diretamente na app.",
                java.util.List.of()
        );
        verify(mensagemProcessadaService).concluir("message-1", "PROCESSED");
    }

    @Test
    void ajudaRespondeComInstrucoes() {
        Map<String, String> response = controller.receber(SECRET, event("!ajuda"));

        assertEquals("processed", response.get("status"));
        verify(wahaService).enviarMensagem(
                eq("🎂 Os aniversários são geridos na VolunteeringApp! " +
                        "Adiciona a data na app e o bot dá os parabéns automaticamente no dia!"),
                anyList()
        );
    }

    @Test
    void mensagemDuplicadaNaoVoltaASerRespondida() {
        when(mensagemProcessadaService.tentarReclamar("message-1")).thenReturn(false);

        Map<String, String> response = controller.receber(SECRET, event("!ajuda"));

        assertEquals("duplicate", response.get("status"));
        verify(wahaService, never()).enviarMensagem(anyString(), anyList());
        verify(mensagemProcessadaService, never()).concluir(anyString(), anyString());
    }

    @Test
    void ignoraMensagemDoProprioBot() {
        Map<String, Object> event = event("!ajuda");
        @SuppressWarnings("unchecked")
        Map<String, Object> payload = (Map<String, Object>) event.get("payload");
        payload.put("fromMe", true);

        Map<String, String> response = controller.receber(SECRET, event);

        assertEquals("ignored", response.get("status"));
        verify(wahaService, never()).enviarMensagem(anyString(), anyList());
    }

    @Test
    void ignoraComandoAntigo() {
        Map<String, Object> event = event("!ajuda");
        @SuppressWarnings("unchecked")
        Map<String, Object> payload = (Map<String, Object>) event.get("payload");
        payload.put("timestamp", Instant.now().minusSeconds(301).getEpochSecond());

        Map<String, String> response = controller.receber(SECRET, event);

        assertEquals("ignored", response.get("status"));
        verify(wahaService, never()).enviarMensagem(anyString(), anyList());
    }

    @Test
    void ignoraMensagemQuandoGrupoNaoEstaConfigurado() {
        when(wahaService.getGroupId()).thenReturn("");

        Map<String, String> response = controller.receber(SECRET, event("!ajuda"));

        assertEquals("ignored", response.get("status"));
        verify(wahaService, never()).enviarMensagem(anyString(), anyList());
    }

    @Test
    void rejeitaSegredoDeWebhookInvalido() {
        assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> controller.receber("wrong-secret", event("!ajuda"))
        );
    }

    private Map<String, Object> event(String body) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("id", "message-1");
        payload.put("timestamp", Instant.now().getEpochSecond());
        payload.put("from", GROUP_ID);
        payload.put("participant", SENDER_ID);
        payload.put("fromMe", false);
        payload.put("pushName", "Ana");
        payload.put("body", body);

        Map<String, Object> event = new HashMap<>();
        event.put("event", "message");
        event.put("session", "default");
        event.put("payload", payload);
        return event;
    }
}

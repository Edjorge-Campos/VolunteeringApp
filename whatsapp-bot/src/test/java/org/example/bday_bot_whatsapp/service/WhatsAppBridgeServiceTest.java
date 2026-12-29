package org.example.bday_bot_whatsapp.service;

import com.google.api.core.ApiFutures;
import com.google.cloud.firestore.CollectionReference;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.WriteResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WhatsAppBridgeServiceTest {

    private WahaService wahaService;
    private DocumentReference statusDoc;
    private WhatsAppBridgeService bridgeService;

    @BeforeEach
    void setUp() {
        Firestore firestore = mock(Firestore.class);
        CollectionReference configCollection = mock(CollectionReference.class);
        statusDoc = mock(DocumentReference.class);
        wahaService = mock(WahaService.class);

        when(firestore.collection("whatsapp_config")).thenReturn(configCollection);
        when(configCollection.document("status")).thenReturn(statusDoc);
        when(statusDoc.set(anyMap())).thenReturn(ApiFutures.immediateFuture(mock(WriteResult.class)));
        when(wahaService.getGroupId()).thenReturn("120363000@g.us");

        bridgeService = new WhatsAppBridgeService(firestore, wahaService, "whatsapp_config", 25, 5_000);
        bridgeService.waitForQrTimeoutMs = 0L;
        bridgeService.waitPollIntervalMs = 0L;
    }

    @Test
    void ignoraComandoDuplicadoOuAntigo() {
        when(wahaService.obterEstadoSessao()).thenReturn(new WahaService.SessionInfo("WORKING", "351912345678@c.us", "Bot"));

        bridgeService.processarComando("req-old", "SEND_TEST_MESSAGE", "", Instant.now().minusSeconds(301));
        verify(wahaService, never()).enviarMensagemDeTeste();
        assertEquals("req-old", bridgeService.getLastHandledCommandId());

        bridgeService.processarComando("req-1", "SEND_TEST_MESSAGE", "", Instant.now());
        bridgeService.processarComando("req-1", "SEND_TEST_MESSAGE", "", Instant.now());
        verify(wahaService).enviarMensagemDeTeste();
    }

    @Test
    void geraCodigoDeEmparelhamentoQuandoSessaoEstaPorLigar() {
        when(wahaService.obterEstadoSessao()).thenReturn(new WahaService.SessionInfo("SCAN_QR_CODE", "", ""));
        when(wahaService.pedirCodigoEmparelhamento("351912345678")).thenReturn("ABCD-1234");

        bridgeService.processarComando("req-code", "REQUEST_PAIRING_CODE", "912 345 678", Instant.now());

        verify(wahaService).garantirSessaoIniciada();
        verify(wahaService).pedirCodigoEmparelhamento("351912345678");
        assertEquals("ABCD-1234", bridgeService.getPairingCode());
        assertEquals("", bridgeService.getPairingError());
        assertEquals("OK", bridgeService.getLastCommandStatus());
    }

    @Test
    void rejeitaCodigoDeEmparelhamentoSeJaEstiverLigado() {
        when(wahaService.obterEstadoSessao()).thenReturn(new WahaService.SessionInfo("WORKING", "351912345678@c.us", "Admin"));

        bridgeService.processarComando("req-code-working", "REQUEST_PAIRING_CODE", "912345678", Instant.now());

        verify(wahaService, never()).pedirCodigoEmparelhamento(anyString());
        assertEquals("ERROR", bridgeService.getLastCommandStatus());
        assertFalse(bridgeService.getPairingError().isBlank());
    }

    @Test
    void atualizaGruposEMembrosQuandoLigado() {
        when(wahaService.obterEstadoSessao()).thenReturn(new WahaService.SessionInfo("WORKING", "351912345678@c.us", "Admin"));
        when(wahaService.listarGrupos()).thenReturn(List.of(new WahaService.WhatsAppGroup("120363000@g.us", "Voluntários")));
        when(wahaService.listarParticipantesDetalhados("120363000@g.us"))
                .thenReturn(List.of(new WahaService.GroupMember("351912345678@c.us", "Ana Silva", "351912345678")));

        bridgeService.processarComando("req-groups", "REFRESH_GROUPS", "", Instant.now());

        verify(wahaService).listarGrupos();
        verify(wahaService).listarParticipantesDetalhados("120363000@g.us");
        assertEquals("OK", bridgeService.getLastCommandStatus());
    }

    @Test
    void logoutLimpaEstadoEChamaTerminarSessao() {
        when(wahaService.obterEstadoSessao()).thenReturn(new WahaService.SessionInfo("SCAN_QR_CODE", "", ""));
        when(wahaService.obterQrCodeBase64()).thenReturn("cXJEYXRh");

        bridgeService.processarComando("req-logout", "LOGOUT_WHATSAPP", "", Instant.now());

        verify(wahaService).terminarSessao();
        assertEquals("OK", bridgeService.getLastCommandStatus());
        assertTrue(WhatsAppBridgeService.isCommandExpired(Instant.now().minusSeconds(400), Instant.now()));
    }

    @Test
    void naoExecutaComandoSeEstadoRunningNaoForPersistido() {
        when(statusDoc.set(anyMap())).thenReturn(
                ApiFutures.immediateFailedFuture(new IllegalStateException("Firestore indisponível"))
        );

        bridgeService.processarComando("req-unpersisted", "SEND_TEST_MESSAGE", "", Instant.now());

        verify(wahaService, never()).enviarMensagemDeTeste();
        assertEquals("ERROR", bridgeService.getLastCommandStatus());
    }

    @Test
    void enviaMensagemDiretaDeTesteQuandoLigado() {
        when(wahaService.obterEstadoSessao()).thenReturn(new WahaService.SessionInfo("WORKING", "351912345678@c.us", "Bot"));

        bridgeService.processarComando(
                "req-direct",
                "SEND_TEST_DIRECT_MESSAGE",
                "912 345 678",
                "Teste de notificação",
                Instant.now()
        );

        verify(wahaService).enviarMensagemDireta("351912345678", "Teste de notificação");
        assertEquals("OK", bridgeService.getLastCommandStatus());
    }

    @Test
    void rejeitaMensagemDiretaDeTesteQuandoDesligadoOuSemMensagem() {
        when(wahaService.obterEstadoSessao()).thenReturn(new WahaService.SessionInfo("SCAN_QR_CODE", "", ""));
        bridgeService.processarComando(
                "req-direct-offline",
                "SEND_TEST_DIRECT_MESSAGE",
                "912345678",
                "Olá",
                Instant.now()
        );
        verify(wahaService, never()).enviarMensagemDireta(anyString(), anyString());
        assertEquals("ERROR", bridgeService.getLastCommandStatus());

        when(wahaService.obterEstadoSessao()).thenReturn(new WahaService.SessionInfo("WORKING", "351912345678@c.us", "Bot"));
        bridgeService.processarComando(
                "req-direct-empty",
                "SEND_TEST_DIRECT_MESSAGE",
                "912345678",
                "   ",
                Instant.now()
        );
        verify(wahaService, never()).enviarMensagemDireta(anyString(), anyString());
        assertEquals("ERROR", bridgeService.getLastCommandStatus());
    }
}

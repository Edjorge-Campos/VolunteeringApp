package org.example.bday_bot_whatsapp.service;

import org.apache.hc.client5.http.impl.classic.CloseableHttpClient;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;

class WahaServiceTest {

    @Test
    void extractJidSuportaStringEMapasWebjs() {
        assertEquals("12345@g.us", WahaService.extractJid(" 12345@g.us "));
        assertEquals("98765@g.us", WahaService.extractJid(Map.of("_serialized", "98765@g.us")));
        assertEquals("351912345678@c.us", WahaService.extractJid(Map.of("user", "351912345678", "server", "c.us")));
        assertNull(WahaService.extractJid("   "));
        assertNull(WahaService.extractJid(null));
    }

    @Test
    void normalizaTelefoneParaEmparelhamentoERejeitaInvalidos() {
        assertEquals("351912345678", WahaService.normalizarTelefoneParaEmparelhamento("912 345 678"));
        assertEquals("351912345678", WahaService.normalizarTelefoneParaEmparelhamento("+351 912-345-678"));
        assertEquals("447911123456", WahaService.normalizarTelefoneParaEmparelhamento("+44 7911 123456"));

        assertThrows(IllegalArgumentException.class, () -> WahaService.normalizarTelefoneParaEmparelhamento("   "));
        assertThrows(IllegalArgumentException.class, () -> WahaService.normalizarTelefoneParaEmparelhamento("abc912345"));
        assertThrows(IllegalArgumentException.class, () -> WahaService.normalizarTelefoneParaEmparelhamento("12345"));
        assertThrows(IllegalArgumentException.class, () -> WahaService.normalizarTelefoneParaEmparelhamento("1234567890123456"));
    }

    @Test
    void limparBase64QrRemovePrefixoDataUri() {
        assertEquals("iVBORw0KGgo=", WahaService.limparBase64Qr("data:image/png;base64,iVBORw0KGgo="));
        assertEquals("iVBORw0KGgo=", WahaService.limparBase64Qr("  iVBORw0KGgo=  "));
        assertEquals("", WahaService.limparBase64Qr("   "));
        assertEquals("", WahaService.limparBase64Qr(null));
    }

    @Test
    void parseGroupsResponseOrdenaDeduplicaEUsoDeFallback() {
        List<Map<String, Object>> raw = List.of(
                Map.of("id", "2@g.us", "subject", "Voluntários Domingo"),
                Map.of("id", "1@g.us", "name", "Apoio Social"),
                Map.of("id", Map.of("_serialized", "3@g.us"), "groupMetadata", Map.of("subject", "Equipa Jovem")),
                Map.of("id", "2@g.us", "subject", "Duplicado"),
                Map.of("id", "351912345678@c.us", "subject", "Contacto privado")
        );

        List<WahaService.WhatsAppGroup> parsed = WahaService.parseGroupsResponse(raw);
        assertEquals(3, parsed.size());
        assertEquals("Apoio Social", parsed.get(0).name());
        assertEquals("Equipa Jovem", parsed.get(1).name());
        assertEquals("Voluntários Domingo", parsed.get(2).name());
    }

    @Test
    void setActiveGroupIdAtualizaFazFallbackEFalhaQuandoVazio() {
        CloseableHttpClient client = mock(CloseableHttpClient.class);
        WahaService service = new WahaService("http://localhost:3000", "key", "default", "", client);

        assertEquals("", service.getGroupId());
        assertThrows(IllegalStateException.class, () -> service.enviarMensagem("Olá", List.of()));

        service.setActiveGroupId(" 120363000@g.us ");
        assertEquals("120363000@g.us", service.getGroupId());

        service.setActiveGroupId("   ");
        assertEquals("", service.getGroupId());

        WahaService withDefault = new WahaService("http://localhost:3000", "key", "default", "999@g.us", client);
        withDefault.setActiveGroupId("111@g.us");
        assertEquals("111@g.us", withDefault.getGroupId());
        withDefault.setActiveGroupId("");
        assertEquals("999@g.us", withDefault.getGroupId());
    }

    @Test
    void enviarMensagemDiretaRejeitaTelefoneOuMensagemInvalidos() {
        CloseableHttpClient client = mock(CloseableHttpClient.class);
        WahaService service = new WahaService("http://localhost:3000", "key", "default", "", client);

        assertThrows(IllegalArgumentException.class, () -> service.enviarMensagemDireta("123", "Olá"));
        assertThrows(IllegalArgumentException.class, () -> service.enviarMensagemDireta("912345678", "   "));
        assertThrows(IllegalArgumentException.class, () -> service.enviarMensagemDireta("912345678", "a".repeat(501)));
    }
}

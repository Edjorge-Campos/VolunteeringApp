package com.edjorge.volunteeringapp.domain;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class TesterNotificationComposerTest {

    @Test
    public void rejeitaQuandoNenhumDestinoEstaSelecionado() {
        assertThrows(IllegalArgumentException.class, () ->
                TesterNotificationComposer.validateRequest(
                        false,
                        false,
                        "Título",
                        "Mensagem",
                        "912345678",
                        TesterNotificationComposer.Preset.CUSTOM
                )
        );
    }

    @Test
    public void rejeitaTituloOuMensagemVaziosOuDemasiadoLongos() {
        assertThrows(IllegalArgumentException.class, () ->
                TesterNotificationComposer.validateRequest(
                        true,
                        false,
                        "   ",
                        "Mensagem válida",
                        "",
                        TesterNotificationComposer.Preset.CUSTOM
                )
        );
        assertThrows(IllegalArgumentException.class, () ->
                TesterNotificationComposer.validateRequest(
                        true,
                        false,
                        "Título",
                        "",
                        "",
                        TesterNotificationComposer.Preset.CUSTOM
                )
        );
        assertThrows(IllegalArgumentException.class, () ->
                TesterNotificationComposer.validateRequest(
                        true,
                        false,
                        "T".repeat(101),
                        "Mensagem",
                        "",
                        TesterNotificationComposer.Preset.CUSTOM
                )
        );
        assertThrows(IllegalArgumentException.class, () ->
                TesterNotificationComposer.validateRequest(
                        true,
                        false,
                        "Título",
                        "M".repeat(381),
                        "",
                        TesterNotificationComposer.Preset.CUSTOM
                )
        );
    }

    @Test
    public void permiteApenasTelemovelSemNumeroEUsoPrioridadeDoPreset() {
        TesterNotificationComposer.ValidatedNotification result =
                TesterNotificationComposer.validateRequest(
                        true,
                        false,
                        "  Turno em breve ",
                        " Começa às 19:00 ",
                        "",
                        TesterNotificationComposer.Preset.SHIFT_REMINDER
                );

        assertTrue(result.isSendToPhone());
        assertFalse(result.isSendToWhatsApp());
        assertEquals("Turno em breve", result.getTitle());
        assertEquals("Começa às 19:00", result.getBody());
        assertEquals("", result.getNormalizedPhone());
        assertEquals("", result.getWhatsAppMessage());
        assertFalse(result.isHighPriorityChannel());
    }

    @Test
    public void validaWhatsappNormalizaTelefoneEFormataMensagemDentroDoLimite() {
        TesterNotificationComposer.ValidatedNotification result =
                TesterNotificationComposer.validateRequest(
                        false,
                        true,
                        "Alerta",
                        "Teste direto",
                        "912 345 678",
                        TesterNotificationComposer.Preset.LOW_ATTENDANCE
                );

        assertFalse(result.isSendToPhone());
        assertTrue(result.isSendToWhatsApp());
        assertEquals("351912345678", result.getNormalizedPhone());
        assertEquals("🧪 Alerta\nTeste direto", result.getWhatsAppMessage());
        assertTrue(result.isHighPriorityChannel());

        assertThrows(IllegalArgumentException.class, () ->
                TesterNotificationComposer.validateRequest(
                        false,
                        true,
                        "Alerta",
                        "Teste direto",
                        "123",
                        TesterNotificationComposer.Preset.CUSTOM
                )
        );

        String longMessage = TesterNotificationComposer.formatWhatsAppMessage(
                "T".repeat(100),
                "M".repeat(450)
        );
        assertEquals(TesterNotificationComposer.MAX_WHATSAPP_MESSAGE_LENGTH, longMessage.length());
    }

    @Test
    public void suportaEnvioSimultaneoParaTelemovelEWhatsapp() {
        TesterNotificationComposer.ValidatedNotification result =
                TesterNotificationComposer.validateRequest(
                        true,
                        true,
                        "Aviso",
                        "Teste nos dois canais",
                        "+351 912-345-678",
                        TesterNotificationComposer.Preset.CUSTOM
                );

        assertTrue(result.isSendToPhone());
        assertTrue(result.isSendToWhatsApp());
        assertEquals("351912345678", result.getNormalizedPhone());
        assertEquals("🧪 Aviso\nTeste nos dois canais", result.getWhatsAppMessage());
        assertTrue(result.isHighPriorityChannel());
    }
}

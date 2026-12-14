package org.example.bday_bot_whatsapp.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FirestoreBirthdayServiceTest {

    @Test
    void normalizaNumeroPortuguesSemIndicativo() {
        assertEquals("351912345678@c.us",
                FirestoreBirthdayService.normalizarTelefoneParaWhatsappId("912 345 678"));
    }

    @Test
    void normalizaNumeroComIndicativoInternacional() {
        assertEquals("351912345678@c.us",
                FirestoreBirthdayService.normalizarTelefoneParaWhatsappId("+351 912-345-678"));
    }

    @Test
    void preservaWhatsappIdExistente() {
        assertEquals("987654321012345@lid",
                FirestoreBirthdayService.normalizarTelefoneParaWhatsappId("987654321012345@lid"));
    }

    @Test
    void devolveNullParaTelefoneVazio() {
        assertNull(FirestoreBirthdayService.normalizarTelefoneParaWhatsappId("   "));
    }
}

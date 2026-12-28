package com.example.primeiraapp.domain;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class WhatsAppPairingValidatorTest {

    @Test
    public void normalizesPortugueseAndInternationalPhones() {
        assertEquals("351912345678", WhatsAppPairingValidator.normalizePhoneForPairing("912 345 678"));
        assertEquals("351912345678", WhatsAppPairingValidator.normalizePhoneForPairing("+351 912-345-678"));
        assertEquals("447911123456", WhatsAppPairingValidator.normalizePhoneForPairing("+44 7911 123456"));
    }

    @Test
    public void rejectsInvalidOrMaliciousInputs() {
        assertThrows(IllegalArgumentException.class, () -> WhatsAppPairingValidator.normalizePhoneForPairing(null));
        assertThrows(IllegalArgumentException.class, () -> WhatsAppPairingValidator.normalizePhoneForPairing("   "));
        assertThrows(IllegalArgumentException.class, () -> WhatsAppPairingValidator.normalizePhoneForPairing("12345"));
        assertThrows(IllegalArgumentException.class, () -> WhatsAppPairingValidator.normalizePhoneForPairing("9123456789012345"));
        assertThrows(IllegalArgumentException.class, () -> WhatsAppPairingValidator.normalizePhoneForPairing("abc912345"));
        assertThrows(IllegalArgumentException.class, () -> WhatsAppPairingValidator.normalizePhoneForPairing("<script>1</script>"));
    }
}

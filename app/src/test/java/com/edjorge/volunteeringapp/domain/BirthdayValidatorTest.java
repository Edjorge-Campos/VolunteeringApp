package com.edjorge.volunteeringapp.domain;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;

public class BirthdayValidatorTest {

    @Test
    public void validatesPortuguesePhoneAndDate() {
        BirthdayValidator.ParsedBirthdayInput result =
                BirthdayValidator.validate("Ana Silva", "912 345 678", "25/04");

        assertEquals("Ana Silva", result.getNome());
        assertEquals("351912345678@c.us", result.getWhatsappId());
        assertEquals(25, result.getDia());
        assertEquals(4, result.getMes());
    }

    @Test
    public void preservesWhatsappLid() {
        BirthdayValidator.ParsedBirthdayInput result =
                BirthdayValidator.validate("João Costa", "987654321012345@lid", "03/11");

        assertEquals("987654321012345@lid", result.getWhatsappId());
        assertEquals(3, result.getDia());
        assertEquals(11, result.getMes());
    }

    @Test
    public void rejectsInvalidCalendarDate() {
        assertThrows(IllegalArgumentException.class,
                () -> BirthdayValidator.validate("Ana", "912345678", "31/02"));
    }

    @Test
    public void rejectsEmptyName() {
        assertThrows(IllegalArgumentException.class,
                () -> BirthdayValidator.validate("   ", "912345678", "25/04"));
    }

    @Test
    public void rejectsInvalidPhone() {
        assertNull(BirthdayValidator.normalizeToWhatsappId("abc"));
        assertThrows(IllegalArgumentException.class,
                () -> BirthdayValidator.validate("Ana", "123", "25/04"));
    }
}

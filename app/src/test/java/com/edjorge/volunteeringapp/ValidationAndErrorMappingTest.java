package com.edjorge.volunteeringapp;

import com.edjorge.volunteeringapp.domain.EmailValidator;
import com.edjorge.volunteeringapp.domain.PhoneValidator;
import com.edjorge.volunteeringapp.domain.RegisterCredentialsValidator;
import com.edjorge.volunteeringapp.domain.RegisterValidationResult;
import com.edjorge.volunteeringapp.domain.RegisterValidator;
import com.edjorge.volunteeringapp.model.AuthException;
import com.edjorge.volunteeringapp.model.LoginCredentials;
import com.edjorge.volunteeringapp.model.RegisterCredentials;
import com.edjorge.volunteeringapp.model.WeeklyAvailability;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseAuthRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirestoreErrorMapper;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ValidationAndErrorMappingTest {

    @Test
    public void phoneValidation() {
        assertNull(PhoneValidator.validate("912 345 678"));
        assertNull(PhoneValidator.validate("+351 912-345-678"));

        assertNotNull(PhoneValidator.validate(""));
        assertNotNull(PhoneValidator.validate("12345"));
        assertNotNull(PhoneValidator.validate("call me at 912345678"));
        assertNotNull(PhoneValidator.validate("12345678901234567890"));
    }

    @Test
    public void maxLengthsOnRegistrationFields() {
        String longName = "A".repeat(121);
        String longPassword = "Aa1" + "a".repeat(126);
        String longEmail = "a".repeat(250) + "@ex.pt";

        assertFalse(EmailValidator.isValid(longEmail));
        assertNotNull(RegisterValidator.validateProfile(longName, "Segunda-feira"));

        RegisterValidationResult result = RegisterCredentialsValidator.validate(
                new RegisterCredentials(longName, "ana@example.com", longPassword, longPassword)
        );
        assertFalse(result.isValid());
        assertNotNull(result.getNameError());
        assertNotNull(result.getPasswordError());
    }

    @Test
    public void availabilityIgnoresOutOfBoundsSlots() {
        assertTrue(WeeklyAvailability.isValidSlotKey("0-8"));
        assertTrue(WeeklyAvailability.isValidSlotKey("6-23"));
        assertFalse(WeeklyAvailability.isValidSlotKey("7-8"));
        assertFalse(WeeklyAvailability.isValidSlotKey("0-24"));
        assertFalse(WeeklyAvailability.isValidSlotKey("99-99"));

        WeeklyAvailability parsed = WeeklyAvailability.fromRaw("0-8, 99-99, 7-10, 2-14");
        assertEquals(2, parsed.getSlotCount());
        assertEquals("0-8,2-14", parsed.serialize());
    }

    @Test
    public void firestoreErrorMapperFallsBackOnInternalErrors() {
        RuntimeException internal = new RuntimeException("PERMISSION_DENIED: projects/my-proj/databases/(default)");
        assertEquals(
                "Operação indisponível.",
                FirestoreErrorMapper.toUserMessage(internal, "Operação indisponível.")
        );

        AuthException domainAuth = new AuthException("Acesso restrito a administradores.");
        assertEquals(
                "Acesso restrito a administradores.",
                FirestoreErrorMapper.toUserMessage(domainAuth, "Fallback")
        );
    }

    @Test
    public void credentialsToStringHidesPassword() {
        LoginCredentials login = new LoginCredentials("admin@example.com", "Pass1234");
        RegisterCredentials reg = new RegisterCredentials("Admin", "admin@example.com", "Pass1234", "Pass1234");

        assertFalse(login.toString().contains("Pass1234"));
        assertFalse(reg.toString().contains("Pass1234"));
    }

    @Test
    public void transientFirestoreCodes() {
        assertTrue(FirebaseAuthRepository.isTransientFirestoreCodeName("UNAVAILABLE"));
        assertTrue(FirebaseAuthRepository.isTransientFirestoreCodeName("DEADLINE_EXCEEDED"));
        assertFalse(FirebaseAuthRepository.isTransientFirestoreCodeName("PERMISSION_DENIED"));
        assertFalse(FirebaseAuthRepository.isTransientFirestoreCodeName("UNAUTHENTICATED"));
        assertFalse(FirebaseAuthRepository.isTransientConnectivityError(new AuthException("Negado")));
        assertFalse(FirebaseAuthRepository.isTransientConnectivityError(null));
    }
}

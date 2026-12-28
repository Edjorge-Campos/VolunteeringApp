package com.example.primeiraapp;

import com.example.primeiraapp.domain.EmailValidator;
import com.example.primeiraapp.domain.PhoneValidator;
import com.example.primeiraapp.domain.RegisterCredentialsValidator;
import com.example.primeiraapp.domain.RegisterValidationResult;
import com.example.primeiraapp.domain.RegisterValidator;
import com.example.primeiraapp.model.AuthException;
import com.example.primeiraapp.model.LoginCredentials;
import com.example.primeiraapp.model.RegisterCredentials;
import com.example.primeiraapp.model.WeeklyAvailability;
import com.example.primeiraapp.repository.firebase.FirebaseAuthRepository;
import com.example.primeiraapp.repository.firebase.FirestoreErrorMapper;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class SecurityHardeningTest {

    @Test
    public void phoneValidatorAceitaFormatosValidosERejeitaEntradasMalformadas() {
        assertNull(PhoneValidator.validate("912 345 678"));
        assertNull(PhoneValidator.validate("+351 912-345-678"));

        assertNotNull(PhoneValidator.validate(""));
        assertNotNull(PhoneValidator.validate("12345"));
        assertNotNull(PhoneValidator.validate("<script>alert(1)</script>"));
        assertNotNull(PhoneValidator.validate("12345678901234567890"));
    }

    @Test
    public void validadoresImpoemLimitesMaximosContraPayloadsExcessivos() {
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
    public void weeklyAvailabilityRejeitaCoordenadasForaDaGrelha() {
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
    public void firestoreErrorMapperNaoExpoeMensagensInternasDeExcecoesInesperadas() {
        RuntimeException internal = new RuntimeException("PERMISSION_DENIED: projects/secret-proj/databases/(default)");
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
    public void credenciaisNaoExpoemPasswordNoToString() {
        LoginCredentials login = new LoginCredentials("admin@example.com", "SuperSecreta123");
        RegisterCredentials reg = new RegisterCredentials("Admin", "admin@example.com", "SuperSecreta123", "SuperSecreta123");

        assertFalse(login.toString().contains("SuperSecreta123"));
        assertFalse(reg.toString().contains("SuperSecreta123"));
    }

    @Test
    public void authRepositoryDistingueFalhaDeRedeTransitoriaDeNegacaoDePermissao() {
        assertTrue(FirebaseAuthRepository.isTransientFirestoreCodeName("UNAVAILABLE"));
        assertTrue(FirebaseAuthRepository.isTransientFirestoreCodeName("DEADLINE_EXCEEDED"));
        assertFalse(FirebaseAuthRepository.isTransientFirestoreCodeName("PERMISSION_DENIED"));
        assertFalse(FirebaseAuthRepository.isTransientFirestoreCodeName("UNAUTHENTICATED"));
        assertFalse(FirebaseAuthRepository.isTransientConnectivityError(new AuthException("Negado")));
        assertFalse(FirebaseAuthRepository.isTransientConnectivityError(null));
    }
}

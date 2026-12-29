package com.edjorge.volunteeringapp;

import com.edjorge.volunteeringapp.model.AuthException;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseAuthErrorMapper;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class RegisterErrorMapperTest {

    @Test
    public void usaMensagemGenericaParaErroInesperadoNoRegisto() {
        assertEquals(
                "Não foi possível criar a conta. Tenta novamente.",
                FirebaseAuthErrorMapper.toRegisterMessage(new IllegalStateException("erro interno"))
        );
    }

    @Test
    public void usaMensagemGenericaAdequadaParaErroInesperadoNoLogin() {
        assertEquals(
                "Não foi possível iniciar sessão. Tenta novamente.",
                FirebaseAuthErrorMapper.toLoginMessage(new IllegalStateException("erro interno"))
        );
    }

    @Test
    public void preservaMensagemDeAuthException() {
        AuthException custom = new AuthException("Email ou palavra-passe incorretos.");
        assertEquals("Email ou palavra-passe incorretos.", FirebaseAuthErrorMapper.toLoginMessage(custom));
    }

    @Test
    public void mapeiaEmailJaRegistadoNoRegisto() {
        String message = FirebaseAuthErrorMapper.toRegisterMessageForCode("ERROR_EMAIL_ALREADY_IN_USE", null);
        assertTrue(message.contains("Já existe uma conta registada"));
    }

    @Test
    public void mapeiaRegistoDesativadoOuRestritoNoFirebase() {
        String disabled = FirebaseAuthErrorMapper.toRegisterMessageForCode("ERROR_OPERATION_NOT_ALLOWED", null);
        assertTrue(disabled.contains("Enable create (sign-up)"));

        String restricted = FirebaseAuthErrorMapper.toRegisterMessageForCode(
                "",
                "An internal error has occurred. [ ADMIN_RESTRICTED_OPERATION ]"
        );
        assertTrue(restricted.contains("Enable create (sign-up)"));
    }

    @Test
    public void mapeiaPoliticaDePalavraPasseEConfiguracaoFirebase() {
        String policy = FirebaseAuthErrorMapper.toRegisterMessageForCode(
                "ERROR_WEAK_PASSWORD",
                "PASSWORD_DOES_NOT_MEET_REQUIREMENTS"
        );
        assertTrue(policy.contains("carácter especial"));

        String weak = FirebaseAuthErrorMapper.toRegisterMessageForCode("ERROR_WEAK_PASSWORD", null);
        assertTrue(weak.contains("requisitos mínimos"));

        String config = FirebaseAuthErrorMapper.toRegisterMessageForCode("CONFIGURATION_NOT_FOUND", null);
        assertTrue(config.contains("CONFIGURATION_NOT_FOUND"));

        String unauthorized = FirebaseAuthErrorMapper.toRegisterMessageForCode("ERROR_APP_NOT_AUTHORIZED", null);
        assertTrue(unauthorized.contains("ERROR_APP_NOT_AUTHORIZED"));
    }

    @Test
    public void mostraCodigoSeguroDesconhecidoEIgnoraDetalheArbitrario() {
        String unknownSafe = FirebaseAuthErrorMapper.toRegisterMessageForCode("ERROR_INTERNAL_ERROR", null);
        assertEquals("Não foi possível criar a conta (ERROR_INTERNAL_ERROR). Tenta novamente.", unknownSafe);

        String unsafe = FirebaseAuthErrorMapper.toRegisterMessageForCode(
                "detalhe interno https://exemplo.com",
                "segredo@exemplo.com"
        );
        assertEquals(FirebaseAuthErrorMapper.DEFAULT_REGISTER_ERROR, unsafe);
    }
}

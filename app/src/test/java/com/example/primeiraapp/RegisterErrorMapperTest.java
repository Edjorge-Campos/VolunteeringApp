package com.example.primeiraapp;

import com.example.primeiraapp.model.AuthException;
import com.example.primeiraapp.repository.firebase.FirebaseAuthErrorMapper;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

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
}

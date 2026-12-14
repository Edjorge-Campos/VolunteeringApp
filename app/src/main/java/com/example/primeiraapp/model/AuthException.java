package com.example.primeiraapp.model;

/**
 * Exceção de domínio de autenticação com mensagem pronta para apresentação ao utilizador,
 * permitindo traduzir erros específicos da infraestrutura (ex.: FirebaseAuthException)
 * sem expor classes do SDK nas camadas superiores.
 */
public class AuthException extends Exception {

    public AuthException(String userMessage) {
        super(userMessage);
    }

    public AuthException(String userMessage, Throwable cause) {
        super(userMessage, cause);
    }
}

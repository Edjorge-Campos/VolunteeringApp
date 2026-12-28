package com.example.primeiraapp.model;

public class AuthException extends Exception {

    public AuthException(String userMessage) {
        super(userMessage);
    }

    public AuthException(String userMessage, Throwable cause) {
        super(userMessage, cause);
    }
}

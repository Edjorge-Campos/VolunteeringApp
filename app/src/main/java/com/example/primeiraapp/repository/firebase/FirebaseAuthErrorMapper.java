package com.example.primeiraapp.repository.firebase;

import androidx.annotation.Nullable;

import com.example.primeiraapp.model.AuthException;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;

/**
 * Tradutor de exceções do Firebase Authentication para mensagens de domínio amigáveis,
 * diferenciando falhas de registo e falhas de início de sessão.
 */
public final class FirebaseAuthErrorMapper {

    public static final String DEFAULT_REGISTER_ERROR =
            "Não foi possível criar a conta. Tenta novamente.";
    public static final String DEFAULT_LOGIN_ERROR =
            "Não foi possível iniciar sessão. Tenta novamente.";
    private static final String NETWORK_ERROR_MESSAGE =
            "Não foi possível ligar ao serviço. Verifica a tua ligação à internet e tenta novamente.";
    private static final String TOO_MANY_REQUESTS_MESSAGE =
            "Foram feitas demasiadas tentativas. Tenta novamente mais tarde.";

    private FirebaseAuthErrorMapper() {
    }

    public static String toRegisterMessage(@Nullable Exception error) {
        if (error instanceof AuthException && error.getMessage() != null) {
            return error.getMessage();
        }
        if (error instanceof FirebaseNetworkException) {
            return NETWORK_ERROR_MESSAGE;
        }
        if (error instanceof FirebaseAuthException) {
            String errorCode = ((FirebaseAuthException) error).getErrorCode();
            if ("ERROR_EMAIL_ALREADY_IN_USE".equals(errorCode)) {
                return "Este email já está registado.";
            }
            if ("ERROR_INVALID_EMAIL".equals(errorCode)) {
                return "Introduz um email válido.";
            }
            if ("ERROR_WEAK_PASSWORD".equals(errorCode)) {
                return "A palavra-passe não cumpre os requisitos mínimos.";
            }
            if ("ERROR_TOO_MANY_REQUESTS".equals(errorCode)) {
                return TOO_MANY_REQUESTS_MESSAGE;
            }
        }
        return DEFAULT_REGISTER_ERROR;
    }

    public static String toLoginMessage(@Nullable Exception error) {
        if (error instanceof AuthException && error.getMessage() != null) {
            return error.getMessage();
        }
        if (error instanceof FirebaseNetworkException) {
            return NETWORK_ERROR_MESSAGE;
        }
        if (error instanceof FirebaseAuthInvalidCredentialsException
                || error instanceof FirebaseAuthInvalidUserException) {
            if (error instanceof FirebaseAuthException) {
                String code = ((FirebaseAuthException) error).getErrorCode();
                if ("ERROR_INVALID_EMAIL".equals(code)) {
                    return "Introduz um email válido.";
                }
                if ("ERROR_USER_DISABLED".equals(code)) {
                    return "Esta conta encontra-se desativada.";
                }
            }
            return "Email ou palavra-passe incorretos.";
        }
        if (error instanceof FirebaseAuthException) {
            String errorCode = ((FirebaseAuthException) error).getErrorCode();
            if ("ERROR_INVALID_EMAIL".equals(errorCode)) {
                return "Introduz um email válido.";
            }
            if ("ERROR_TOO_MANY_REQUESTS".equals(errorCode)) {
                return TOO_MANY_REQUESTS_MESSAGE;
            }
            if ("ERROR_WRONG_PASSWORD".equals(errorCode)
                    || "ERROR_USER_NOT_FOUND".equals(errorCode)
                    || "ERROR_INVALID_CREDENTIAL".equals(errorCode)) {
                return "Email ou palavra-passe incorretos.";
            }
        }
        return DEFAULT_LOGIN_ERROR;
    }

    public static AuthException toRegisterException(@Nullable Exception error) {
        return new AuthException(toRegisterMessage(error), error);
    }

    public static AuthException toLoginException(@Nullable Exception error) {
        return new AuthException(toLoginMessage(error), error);
    }
}

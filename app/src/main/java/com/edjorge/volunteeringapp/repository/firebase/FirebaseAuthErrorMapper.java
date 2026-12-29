package com.edjorge.volunteeringapp.repository.firebase;

import androidx.annotation.Nullable;

import com.edjorge.volunteeringapp.model.AuthException;
import com.google.firebase.FirebaseException;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseAuthWeakPasswordException;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class FirebaseAuthErrorMapper {

    public static final String DEFAULT_REGISTER_ERROR =
            "Não foi possível criar a conta. Tenta novamente.";
    public static final String DEFAULT_LOGIN_ERROR =
            "Não foi possível iniciar sessão. Tenta novamente.";
    private static final String INVALID_CREDENTIALS_MESSAGE =
            "Email ou palavra-passe incorretos.";
    private static final String NETWORK_ERROR_MESSAGE =
            "Não foi possível ligar ao serviço. Verifica a tua ligação à internet e tenta novamente.";
    private static final String TOO_MANY_REQUESTS_MESSAGE =
            "Foram feitas demasiadas tentativas. Tenta novamente mais tarde.";
    private static final String EMAIL_ALREADY_IN_USE_MESSAGE =
            "Já existe uma conta registada com este email. Inicia sessão ou usa 'Esqueci-me da palavra-passe'.";
    private static final String REGISTRATION_DISABLED_ON_FIREBASE_MESSAGE =
            "O registo de novas contas está desativado no Firebase Authentication. Ativa o método Email/Password e 'Enable create (sign-up)' na Consola Firebase.";
    private static final Pattern SAFE_CODE_PATTERN = Pattern.compile("^[A-Z0-9_]{3,48}$");
    private static final Pattern BRACKET_CODE_PATTERN = Pattern.compile("\\[\\s*([A-Z0-9_]{3,48})\\s*\\]");

    private FirebaseAuthErrorMapper() {
    }

    public static String toRegisterMessage(@Nullable Exception error) {
        if (error instanceof AuthException && error.getMessage() != null) {
            return error.getMessage();
        }
        if (error instanceof FirebaseNetworkException) {
            return NETWORK_ERROR_MESSAGE;
        }
        if (error instanceof FirebaseAuthUserCollisionException) {
            return EMAIL_ALREADY_IN_USE_MESSAGE;
        }
        if (error instanceof FirebaseAuthWeakPasswordException) {
            return toRegisterMessageForCode(
                    ((FirebaseAuthWeakPasswordException) error).getErrorCode(),
                    error.getMessage()
            );
        }
        if (error instanceof FirebaseAuthException) {
            return toRegisterMessageForCode(
                    ((FirebaseAuthException) error).getErrorCode(),
                    error.getMessage()
            );
        }
        if (error instanceof FirebaseException) {
            return toRegisterMessageForCode(
                    extractBracketCode(error.getMessage()),
                    error.getMessage()
            );
        }
        return DEFAULT_REGISTER_ERROR;
    }

    public static String toRegisterMessageForCode(@Nullable String errorCode, @Nullable String rawDetail) {
        String code = errorCode == null ? "" : errorCode.trim().toUpperCase(Locale.ROOT);
        String detail = rawDetail == null ? "" : rawDetail.toUpperCase(Locale.ROOT);

        if ("ERROR_EMAIL_ALREADY_IN_USE".equals(code)
                || detail.contains("EMAIL_EXISTS")
                || detail.contains("EMAIL_ALREADY_IN_USE")) {
            return EMAIL_ALREADY_IN_USE_MESSAGE;
        }
        if ("ERROR_INVALID_EMAIL".equals(code) || detail.contains("INVALID_EMAIL")) {
            return "Introduz um email válido.";
        }
        if (detail.contains("PASSWORD_DOES_NOT_MEET_REQUIREMENTS")) {
            return "A palavra-passe não cumpre a política configurada no Firebase (tenta incluir também um carácter especial).";
        }
        if ("ERROR_WEAK_PASSWORD".equals(code) || detail.contains("WEAK_PASSWORD")) {
            return "A palavra-passe não cumpre os requisitos mínimos de segurança.";
        }
        if ("ERROR_OPERATION_NOT_ALLOWED".equals(code)
                || "ERROR_ADMIN_RESTRICTED_OPERATION".equals(code)
                || "ADMIN_RESTRICTED_OPERATION".equals(code)
                || detail.contains("ADMIN_RESTRICTED_OPERATION")
                || detail.contains("OPERATION_NOT_ALLOWED")) {
            return REGISTRATION_DISABLED_ON_FIREBASE_MESSAGE;
        }
        if ("ERROR_TOO_MANY_REQUESTS".equals(code)
                || detail.contains("TOO_MANY_REQUESTS")
                || detail.contains("TOO_MANY_ATTEMPTS")) {
            return TOO_MANY_REQUESTS_MESSAGE;
        }
        if ("ERROR_NETWORK_REQUEST_FAILED".equals(code) || detail.contains("NETWORK_ERROR")) {
            return NETWORK_ERROR_MESSAGE;
        }
        if ("ERROR_APP_NOT_AUTHORIZED".equals(code)
                || "ERROR_INVALID_API_KEY".equals(code)
                || "CONFIGURATION_NOT_FOUND".equals(code)
                || detail.contains("CONFIGURATION_NOT_FOUND")
                || detail.contains("RECAPTCHA")
                || detail.contains("APP_NOT_AUTHORIZED")) {
            return "Erro de configuração do Firebase para esta app"
                    + (code.isEmpty() ? "" : " (" + code + ")")
                    + ". Verifica o google-services.json e a configuração de Authentication na Consola Firebase.";
        }
        if (SAFE_CODE_PATTERN.matcher(code).matches()) {
            return "Não foi possível criar a conta (" + code + "). Tenta novamente.";
        }
        return DEFAULT_REGISTER_ERROR;
    }

    static String extractBracketCode(@Nullable String message) {
        if (message == null || message.trim().isEmpty()) {
            return "";
        }
        Matcher matcher = BRACKET_CODE_PATTERN.matcher(message);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return "";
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
            }
            return INVALID_CREDENTIALS_MESSAGE;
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
                    || "ERROR_INVALID_CREDENTIAL".equals(errorCode)
                    || "ERROR_USER_DISABLED".equals(errorCode)) {
                return INVALID_CREDENTIALS_MESSAGE;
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

    public static String toPasswordResetMessage(@Nullable Exception error) {
        if (error instanceof AuthException && error.getMessage() != null) {
            return error.getMessage();
        }
        if (error instanceof FirebaseNetworkException) {
            return NETWORK_ERROR_MESSAGE;
        }
        if (error instanceof FirebaseAuthException) {
            String errorCode = ((FirebaseAuthException) error).getErrorCode();
            if ("ERROR_INVALID_EMAIL".equals(errorCode)) {
                return "Introduz um email válido.";
            }
            if ("ERROR_TOO_MANY_REQUESTS".equals(errorCode)) {
                return TOO_MANY_REQUESTS_MESSAGE;
            }
        }
        return "Não foi possível enviar o email de recuperação. Tenta novamente.";
    }
}

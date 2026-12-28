package com.example.primeiraapp.repository.firebase;

import androidx.annotation.Nullable;

import com.example.primeiraapp.model.AuthException;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.firestore.FirebaseFirestoreException;

/**
 * Sanitiza exceções técnicas do Firestore/rede em mensagens seguras para a interface,
 * evitando expor caminhos internos da base de dados ou detalhes de implementação (OWASP M8).
 */
public final class FirestoreErrorMapper {

    private FirestoreErrorMapper() {
    }

    public static String toUserMessage(@Nullable Exception error, String fallbackMessage) {
        if (error == null) {
            return fallbackMessage;
        }
        if (error instanceof AuthException || error instanceof IllegalArgumentException) {
            String message = error.getMessage();
            return (message != null && !message.trim().isEmpty()) ? message : fallbackMessage;
        }
        if (error instanceof FirebaseNetworkException) {
            return "Sem ligação ao serviço. Verifica a tua ligação à internet e tenta novamente.";
        }
        if (error instanceof FirebaseFirestoreException) {
            FirebaseFirestoreException firestoreError = (FirebaseFirestoreException) error;
            switch (firestoreError.getCode()) {
                case PERMISSION_DENIED:
                case UNAUTHENTICATED:
                    return "Sem permissão para esta operação. Confirma a sessão e se as regras Firestore estão atualizadas.";
                case UNAVAILABLE:
                case DEADLINE_EXCEEDED:
                    return "Serviço temporariamente indisponível. Tenta novamente dentro de instantes.";
                case ALREADY_EXISTS:
                    return isSafeDomainMessage(firestoreError.getMessage())
                            ? firestoreError.getMessage()
                            : "Este registo já existe.";
                case NOT_FOUND:
                    return isSafeDomainMessage(firestoreError.getMessage())
                            ? firestoreError.getMessage()
                            : "O registo solicitado já não se encontra disponível.";
                case FAILED_PRECONDITION:
                case ABORTED:
                    return isSafeDomainMessage(firestoreError.getMessage())
                            ? firestoreError.getMessage()
                            : "Não foi possível concluir a operação devido a uma alteração concorrente.";
                default:
                    return fallbackMessage;
            }
        }
        return fallbackMessage;
    }

    private static boolean isSafeDomainMessage(@Nullable String message) {
        return message != null
                && !message.trim().isEmpty()
                && !message.contains("PERMISSION_DENIED")
                && !message.contains("projects/")
                && !message.contains("databases/");
    }
}

package com.example.primeiraapp.repository;

/**
 * Contrato assíncrono genérico para resultados da camada de dados,
 * substituindo múltiplos callbacks específicos redundantes.
 *
 * @param <T> Tipo do resultado em caso de sucesso.
 */
public interface ResultCallback<T> {
    void onSuccess(T result);

    void onError(Exception error);
}

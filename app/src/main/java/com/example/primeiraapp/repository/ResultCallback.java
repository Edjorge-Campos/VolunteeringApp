package com.example.primeiraapp.repository;

public interface ResultCallback<T> {
    void onSuccess(T result);

    void onError(Exception error);
}

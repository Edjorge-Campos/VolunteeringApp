package com.edjorge.volunteeringapp.repository;

public interface ResultCallback<T> {
    void onSuccess(T result);

    void onError(Exception error);
}

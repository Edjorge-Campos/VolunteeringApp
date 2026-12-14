package com.example.primeiraapp.data;

import com.example.primeiraapp.model.Birthday;

import java.util.List;

public interface BirthdayCallback {
    void onSuccess(List<Birthday> birthdays);
    void onError(Exception error);
}

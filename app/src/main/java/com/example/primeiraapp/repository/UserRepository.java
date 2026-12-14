package com.example.primeiraapp.repository;

import androidx.annotation.Nullable;

import com.example.primeiraapp.model.UserProfile;
import com.example.primeiraapp.model.WeeklyAvailability;

/**
 * Contrato de persistência para perfis de utilizador, contactos e disponibilidade semanal.
 */
public interface UserRepository {

    void getProfile(String userId, @Nullable String fallbackEmail, ResultCallback<UserProfile> callback);

    void saveProfile(UserProfile profile, ResultCallback<Void> callback);

    void updatePhoneNumber(String userId, String phoneNumber, ResultCallback<Void> callback);

    void updateAvailability(String userId, WeeklyAvailability availability, ResultCallback<Void> callback);
}

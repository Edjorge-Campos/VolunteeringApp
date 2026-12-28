package com.edjorge.volunteeringapp.repository;

import androidx.annotation.Nullable;

import com.edjorge.volunteeringapp.model.UserProfile;
import com.edjorge.volunteeringapp.model.WeeklyAvailability;

public interface UserRepository {

    void getProfile(String userId, @Nullable String fallbackEmail, ResultCallback<UserProfile> callback);

    void saveProfile(UserProfile profile, ResultCallback<Void> callback);

    void updatePhoneNumber(String userId, String phoneNumber, ResultCallback<Void> callback);

    void updateAvailability(String userId, WeeklyAvailability availability, ResultCallback<Void> callback);
}

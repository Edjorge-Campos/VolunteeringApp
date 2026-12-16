package com.example.primeiraapp.repository.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.primeiraapp.domain.PhoneValidator;
import com.example.primeiraapp.domain.RegisterValidator;
import com.example.primeiraapp.model.UserProfile;
import com.example.primeiraapp.model.WeeklyAvailability;
import com.example.primeiraapp.repository.ResultCallback;
import com.example.primeiraapp.repository.UserRepository;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Implementação Firestore de {@link UserRepository} para a coleção {@code Users}.
 */
public class FirebaseUserRepository extends BaseFirestoreRepository implements UserRepository {

    public FirebaseUserRepository() {
        super();
    }

    public FirebaseUserRepository(@NonNull FirebaseFirestore firestore) {
        super(firestore);
    }

    @Override
    public void getProfile(String userId, @Nullable String fallbackEmail, ResultCallback<UserProfile> callback) {
        if (isBlank(userId)) {
            callback.onError(new IllegalArgumentException("UID do utilizador inválido."));
            return;
        }

        getFirestore().collection(FirestoreSchema.Users.COLLECTION)
                .document(userId.trim())
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!snapshot.exists()) {
                        callback.onSuccess(null);
                        return;
                    }
                    String storedEmail = snapshot.getString(FirestoreSchema.Users.FIELD_EMAIL);
                    String effectiveEmail = !isBlank(storedEmail) ? storedEmail : fallbackEmail;
                    UserProfile profile = new UserProfile(
                            userId.trim(),
                            effectiveEmail,
                            snapshot.getString(FirestoreSchema.Users.FIELD_DISPLAY_NAME),
                            snapshot.getString(FirestoreSchema.Users.FIELD_PHONE_NUMBER),
                            WeeklyAvailability.fromRaw(snapshot.getString(FirestoreSchema.Users.FIELD_AVAILABILITY))
                    );
                    callback.onSuccess(profile);
                })
                .addOnFailureListener(callback::onError);
    }

    @Override
    public void saveProfile(UserProfile profile, ResultCallback<Void> callback) {
        if (profile == null || isBlank(profile.getUserId())) {
            callback.onError(new IllegalArgumentException("Perfil de utilizador inválido."));
            return;
        }
        String profileValidationError = RegisterValidator.validateProfile(
                profile.getDisplayName(),
                profile.getAvailability()
        );
        if (profileValidationError != null) {
            callback.onError(new IllegalArgumentException(profileValidationError));
            return;
        }
        if (profile.hasPhoneNumber()) {
            String phoneError = PhoneValidator.validate(profile.getPhoneNumber());
            if (phoneError != null) {
                callback.onError(new IllegalArgumentException(phoneError));
                return;
            }
        }

        Map<String, Object> values = new HashMap<>();
        values.put(FirestoreSchema.Users.FIELD_DISPLAY_NAME, profile.getDisplayName());
        values.put(FirestoreSchema.Users.FIELD_EMAIL, profile.getEmail());
        values.put(FirestoreSchema.Users.FIELD_AVAILABILITY, profile.getAvailability());
        if (profile.hasPhoneNumber()) {
            values.put(FirestoreSchema.Users.FIELD_PHONE_NUMBER, profile.getPhoneNumber());
        }

        forwardVoidTask(
                getFirestore().collection(FirestoreSchema.Users.COLLECTION)
                        .document(profile.getUserId())
                        .set(values, SetOptions.merge()),
                callback
        );
    }

    @Override
    public void updatePhoneNumber(String userId, String phoneNumber, ResultCallback<Void> callback) {
        if (isBlank(userId)) {
            callback.onError(new IllegalArgumentException("Sessão inválida. Inicia sessão primeiro."));
            return;
        }
        String phoneError = PhoneValidator.validate(phoneNumber);
        if (phoneError != null) {
            callback.onError(new IllegalArgumentException(phoneError));
            return;
        }

        Map<String, Object> updates = Collections.singletonMap(
                FirestoreSchema.Users.FIELD_PHONE_NUMBER,
                phoneNumber.trim()
        );

        forwardVoidTask(
                getFirestore().collection(FirestoreSchema.Users.COLLECTION)
                        .document(userId.trim())
                        .set(updates, SetOptions.merge()),
                callback
        );
    }

    @Override
    public void updateAvailability(String userId, WeeklyAvailability availability, ResultCallback<Void> callback) {
        if (isBlank(userId)) {
            callback.onError(new IllegalArgumentException("Sessão expirada. Faça login novamente."));
            return;
        }
        String serialized = availability == null ? "" : availability.serialize();
        if (serialized.length() > 1500) {
            callback.onError(new IllegalArgumentException("A disponibilidade excede o limite permitido."));
            return;
        }
        Map<String, Object> updates = Collections.singletonMap(
                FirestoreSchema.Users.FIELD_AVAILABILITY,
                serialized
        );

        forwardVoidTask(
                getFirestore().collection(FirestoreSchema.Users.COLLECTION)
                        .document(userId.trim())
                        .set(updates, SetOptions.merge()),
                callback
        );
    }
}

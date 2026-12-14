package com.example.primeiraapp.repository.firebase;

import androidx.annotation.NonNull;

import com.example.primeiraapp.domain.BirthdayValidator;
import com.example.primeiraapp.model.Birthday;
import com.example.primeiraapp.repository.BirthdayRepository;
import com.example.primeiraapp.repository.ResultCallback;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Implementação Firestore de {@link BirthdayRepository} para a coleção {@code aniversarios}.
 */
public class FirebaseBirthdayRepository extends BaseFirestoreRepository implements BirthdayRepository {

    public FirebaseBirthdayRepository() {
        super();
    }

    public FirebaseBirthdayRepository(@NonNull FirebaseFirestore firestore) {
        super(firestore);
    }

    @Override
    public void getAllBirthdays(ResultCallback<List<Birthday>> callback) {
        firestore.collection(FirestoreSchema.Birthdays.COLLECTION)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<Birthday> birthdays = mapQuerySnapshot(snapshot, Birthday.class, Birthday::setId);
                    birthdays.sort(Birthday.NATURAL_ORDER);
                    callback.onSuccess(birthdays);
                })
                .addOnFailureListener(callback::onError);
    }

    @Override
    public void addBirthday(
            BirthdayValidator.ParsedBirthdayInput input,
            String createdByUid,
            ResultCallback<Void> callback
    ) {
        if (input == null) {
            callback.onError(new IllegalArgumentException("Dados de aniversário inválidos."));
            return;
        }
        if (isBlank(createdByUid)) {
            callback.onError(new IllegalArgumentException("Sessão inválida. Inicie sessão primeiro."));
            return;
        }

        Map<String, Object> payload = buildPayload(
                input.getNome(),
                input.getTelefone(),
                input.getWhatsappId(),
                input.getDia(),
                input.getMes(),
                true,
                createdByUid.trim()
        );

        forwardVoidTask(
                firestore.collection(FirestoreSchema.Birthdays.COLLECTION).add(payload),
                callback
        );
    }

    @Override
    public void updateActiveStatus(Birthday birthday, boolean active, ResultCallback<Void> callback) {
        if (birthday == null || isBlank(birthday.getId())) {
            callback.onError(new IllegalArgumentException("Aniversário inválido."));
            return;
        }

        Map<String, Object> payload = buildPayload(
                birthday.getNome(),
                birthday.getTelefone(),
                birthday.getWhatsappId(),
                birthday.getDia(),
                birthday.getMes(),
                active,
                birthday.getCreatedBy()
        );

        forwardVoidTask(
                firestore.collection(FirestoreSchema.Birthdays.COLLECTION)
                        .document(birthday.getId().trim())
                        .set(payload),
                callback
        );
    }

    @Override
    public void deleteBirthday(String birthdayId, ResultCallback<Void> callback) {
        if (isBlank(birthdayId)) {
            callback.onError(new IllegalArgumentException("ID de aniversário inválido."));
            return;
        }

        forwardVoidTask(
                firestore.collection(FirestoreSchema.Birthdays.COLLECTION)
                        .document(birthdayId.trim())
                        .delete(),
                callback
        );
    }

    public static Map<String, Object> buildPayload(
            String nome,
            String telefone,
            String whatsappId,
            int dia,
            int mes,
            boolean ativo,
            String createdByUid
    ) {
        Map<String, Object> payload = new HashMap<>(8);
        payload.put(FirestoreSchema.Birthdays.FIELD_NAME, nome);
        payload.put(FirestoreSchema.Birthdays.FIELD_PHONE, telefone == null ? "" : telefone);
        payload.put(FirestoreSchema.Birthdays.FIELD_WHATSAPP_ID, whatsappId);
        payload.put(FirestoreSchema.Birthdays.FIELD_DAY, dia);
        payload.put(FirestoreSchema.Birthdays.FIELD_MONTH, mes);
        payload.put(FirestoreSchema.Birthdays.FIELD_ACTIVE, ativo);
        payload.put(FirestoreSchema.Birthdays.FIELD_CREATED_BY, createdByUid);
        payload.put(FirestoreSchema.Birthdays.FIELD_UPDATED_AT, FieldValue.serverTimestamp());
        return payload;
    }
}

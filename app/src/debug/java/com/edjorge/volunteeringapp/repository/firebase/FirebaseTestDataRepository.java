package com.edjorge.volunteeringapp.repository.firebase;

import androidx.annotation.NonNull;

import com.edjorge.volunteeringapp.model.Shift;
import com.edjorge.volunteeringapp.model.TestDataSummary;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.TestDataRepository;
import com.edjorge.volunteeringapp.util.AppLogger;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

// Stores temporary test records in test_data so whatsapp-bot never picks them up.
public final class FirebaseTestDataRepository extends BaseFirestoreRepository
        implements TestDataRepository {

    public static final String SOURCE = "android-test-lab-v1";
    private static final String TAG = "FirebaseTestDataRepo";
    private static final int TEST_USER_COUNT = 150;
    private static final int BATCH_SIZE = 400;
    static final String COLLECTION = "test_data";

    private static final String[] FIRST_NAMES = {
            "Ana", "Bruno", "Carla", "Diogo", "Eva", "Filipe", "Gonçalo", "Helena",
            "Inês", "João", "Leonor", "Miguel", "Nádia", "Óscar", "Rita", "Tiago"
    };
    private static final String[] LAST_NAMES = {
            "Silva", "Santos", "Ferreira", "Pereira", "Oliveira", "Costa", "Martins",
            "Rodrigues", "Almeida", "Sousa"
    };

    public FirebaseTestDataRepository() {
        super();
    }

    public FirebaseTestDataRepository(@NonNull FirebaseFirestore firestore) {
        super(firestore);
    }

    @Override
    public void createDemoData(String ownerUid, ResultCallback<TestDataSummary> callback) {
        if (isBlank(ownerUid)) {
            callback.onError(new IllegalArgumentException("Sessão de administrador inválida."));
            return;
        }

        new FirebaseShiftRepository(getFirestore()).getAllOpenShifts(new ResultCallback<List<Shift>>() {
            @Override
            public void onSuccess(List<Shift> shifts) {
                if (shifts == null || shifts.isEmpty()) {
                    callback.onError(new IllegalStateException(
                            "Cria pelo menos um turno aberto antes de gerar os utilizadores de teste."
                    ));
                    return;
                }

                String runId = UUID.randomUUID().toString().replace("-", "");
                List<Map<String, Object>> records = new ArrayList<>();
                Map<String, Integer> signupsByShift = new LinkedHashMap<>();
                List<String> sampleNames = new ArrayList<>();
                int signupCount = 0;

                for (int i = 0; i < TEST_USER_COUNT; i++) {
                    String userId = String.format(Locale.ROOT, "test_%s_%03d", runId.substring(0, 12), i + 1);
                    String name = createName(i);
                    if (sampleNames.size() < 5) {
                        sampleNames.add(name);
                    }

                    records.add(createRecord(ownerUid, runId, "user", i, userId, name,
                            String.format(Locale.ROOT, "voluntario%03d@teste.invalid", i + 1),
                            "", "", 1 + (i % 28),
                            1 + (i % 12), ""));
                    records.add(createRecord(ownerUid, runId, "birthday", i, userId, name,
                            "", "", "", 1 + (i % 28), 1 + (i % 12), ""));

                    int userShiftCount = Math.min(shifts.size(), 1 + (i % 3));
                    for (int j = 0; j < userShiftCount; j++) {
                        Shift shift = shifts.get((i + j) % shifts.size());
                        records.add(createRecord(ownerUid, runId, "signup", i, userId, name,
                                "", "", "", 1 + (i % 28), 1 + (i % 12), shift.getId()));
                        signupsByShift.put(
                                shift.getId(),
                                signupsByShift.getOrDefault(shift.getId(), 0) + 1
                        );
                        signupCount++;
                    }
                }

                TestDataSummary summary = new TestDataSummary(
                        TEST_USER_COUNT,
                        TEST_USER_COUNT,
                        signupCount,
                        sampleNames,
                        signupsByShift
                );
                commitRecords(records, 0, summary, callback);
            }

            @Override
            public void onError(Exception error) {
                callback.onError(error);
            }
        });
    }

    @Override
    public void getDemoDataSummary(String ownerUid, ResultCallback<TestDataSummary> callback) {
        if (isBlank(ownerUid)) {
            callback.onError(new IllegalArgumentException("Sessão de administrador inválida."));
            return;
        }

        getFirestore().collection(COLLECTION)
                .whereEqualTo("source", SOURCE)
                .whereEqualTo("ownerUid", ownerUid.trim())
                .get()
                .addOnSuccessListener(snapshot -> {
                    int users = 0;
                    int birthdays = 0;
                    int signups = 0;
                    List<String> sampleNames = new ArrayList<>();
                    Map<String, Integer> signupsByShift = new LinkedHashMap<>();

                    for (QueryDocumentSnapshot document : snapshot) {
                        String type = document.getString("type");
                        if ("user".equals(type)) {
                            users++;
                            String name = document.getString("displayName");
                            if (name != null && sampleNames.size() < 5) {
                                sampleNames.add(name);
                            }
                        } else if ("birthday".equals(type)) {
                            birthdays++;
                        } else if ("signup".equals(type)) {
                            signups++;
                            String shiftId = document.getString("shiftId");
                            if (!isBlank(shiftId)) {
                                signupsByShift.put(
                                        shiftId,
                                        signupsByShift.getOrDefault(shiftId, 0) + 1
                                );
                            }
                        }
                    }

                    callback.onSuccess(new TestDataSummary(
                            users, birthdays, signups, sampleNames, signupsByShift
                    ));
                })
                .addOnFailureListener(callback::onError);
    }

    @Override
    public void resetDemoData(String ownerUid, ResultCallback<Integer> callback) {
        if (isBlank(ownerUid)) {
            callback.onError(new IllegalArgumentException("Sessão de administrador inválida."));
            return;
        }

        getFirestore().collection(COLLECTION)
                .whereEqualTo("source", SOURCE)
                .whereEqualTo("ownerUid", ownerUid.trim())
                .get()
                .addOnSuccessListener(snapshot -> deleteDocuments(snapshot.getDocuments(), 0, callback))
                .addOnFailureListener(error -> {
                    AppLogger.e(TAG, "Não foi possível consultar os dados de teste para limpeza", error);
                    callback.onError(error);
                });
    }

    private void commitRecords(
            List<Map<String, Object>> records,
            int start,
            TestDataSummary summary,
            ResultCallback<TestDataSummary> callback
    ) {
        WriteBatch batch = getFirestore().batch();
        int end = Math.min(start + BATCH_SIZE, records.size());
        for (int i = start; i < end; i++) {
            batch.set(getFirestore().collection(COLLECTION).document(), records.get(i));
        }

        batch.commit()
                .addOnSuccessListener(unused -> {
                    if (end < records.size()) {
                        commitRecords(records, end, summary, callback);
                    } else {
                        callback.onSuccess(summary);
                    }
                })
                .addOnFailureListener(error -> {
                    AppLogger.e(TAG, "Não foi possível guardar o lote de dados de teste", error);
                    callback.onError(error);
                });
    }

    private void deleteDocuments(
            List<DocumentSnapshot> documents,
            int start,
            ResultCallback<Integer> callback
    ) {
        if (start >= documents.size()) {
            callback.onSuccess(documents.size());
            return;
        }

        WriteBatch batch = getFirestore().batch();
        int end = Math.min(start + BATCH_SIZE, documents.size());
        for (int i = start; i < end; i++) {
            batch.delete(documents.get(i).getReference());
        }

        batch.commit()
                .addOnSuccessListener(unused -> deleteDocuments(documents, end, callback))
                .addOnFailureListener(error -> {
                    AppLogger.e(TAG, "Não foi possível limpar os dados de teste", error);
                    callback.onError(error);
                });
    }

    private Map<String, Object> createRecord(
            String ownerUid,
            String runId,
            String type,
            int index,
            String userId,
            String displayName,
            String email,
            String phone,
            String availability,
            int birthdayDay,
            int birthdayMonth,
            String shiftId
    ) {
        Map<String, Object> record = new HashMap<>(15);
        record.put("source", SOURCE);
        record.put("ownerUid", ownerUid.trim());
        record.put("runId", runId);
        record.put("type", type);
        record.put("index", index);
        record.put("userId", userId);
        record.put("displayName", displayName);
        record.put("email", email);
        record.put("phoneNumber", phone);
        record.put("availability", availability);
        record.put("birthdayDay", birthdayDay);
        record.put("birthdayMonth", birthdayMonth);
        record.put("birthdayActive", false);
        record.put("shiftId", shiftId);
        record.put("createdAt", FieldValue.serverTimestamp());
        return record;
    }

    private static String createName(int index) {
        String firstName = FIRST_NAMES[index % FIRST_NAMES.length];
        String lastName = LAST_NAMES[(index / FIRST_NAMES.length) % LAST_NAMES.length];
        return String.format(Locale.ROOT, "%s %s %03d", firstName, lastName, index + 1);
    }
}

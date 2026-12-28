package com.example.primeiraapp.repository.firebase;

import androidx.annotation.NonNull;

import com.example.primeiraapp.model.Shift;
import com.example.primeiraapp.model.ShiftSignup;
import com.example.primeiraapp.model.enums.ShiftStatus;
import com.example.primeiraapp.model.enums.Weekday;
import com.example.primeiraapp.repository.ResultCallback;
import com.example.primeiraapp.repository.ShiftRepository;
import com.example.primeiraapp.util.AppLogger;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Implementação Firestore de {@link ShiftRepository} para a coleção {@code turnos}
 * e subcoleção {@code signups}, usando transações atómicas para eliminar race conditions.
 */
public class FirebaseShiftRepository extends BaseFirestoreRepository implements ShiftRepository {

    private static final String TAG = "FirebaseShiftRepo";

    public FirebaseShiftRepository() {
        super();
    }

    public FirebaseShiftRepository(@NonNull FirebaseFirestore firestore) {
        super(firestore);
    }

    @Override
    public void getOpenShiftsByWeekday(Weekday weekday, ResultCallback<List<Shift>> callback) {
        if (weekday == null) {
            callback.onError(new IllegalArgumentException("O dia da semana é obrigatório."));
            return;
        }

        getFirestore().collection(FirestoreSchema.Shifts.COLLECTION)
                .whereEqualTo(FirestoreSchema.Shifts.FIELD_WEEKDAY, weekday.getFirestoreValue())
                .whereEqualTo(FirestoreSchema.Shifts.FIELD_STATUS, ShiftStatus.OPEN.getFirestoreValue())
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<Shift> shifts = mapQuerySnapshot(snapshot, Shift.class, Shift::setId);
                    Collections.sort(shifts);
                    callback.onSuccess(shifts);
                })
                .addOnFailureListener(error -> {
                    AppLogger.e(TAG, "Erro ao consultar turnos por dia da semana", error);
                    callback.onError(error);
                });
    }

    @Override
    public void getShiftsByWeekday(Weekday weekday, ResultCallback<List<Shift>> callback) {
        if (weekday == null) {
            callback.onError(new IllegalArgumentException("O dia da semana é obrigatório."));
            return;
        }

        getFirestore().collection(FirestoreSchema.Shifts.COLLECTION)
                .whereEqualTo(FirestoreSchema.Shifts.FIELD_WEEKDAY, weekday.getFirestoreValue())
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<Shift> shifts = mapQuerySnapshot(snapshot, Shift.class, Shift::setId);
                    Collections.sort(shifts);
                    callback.onSuccess(shifts);
                })
                .addOnFailureListener(error -> {
                    AppLogger.e(TAG, "Erro ao consultar turnos por dia da semana", error);
                    callback.onError(error);
                });
    }

    @Override
    public void getAllOpenShifts(ResultCallback<List<Shift>> callback) {
        getFirestore().collection(FirestoreSchema.Shifts.COLLECTION)
                .whereEqualTo(FirestoreSchema.Shifts.FIELD_STATUS, ShiftStatus.OPEN.getFirestoreValue())
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<Shift> shifts = mapQuerySnapshot(snapshot, Shift.class, Shift::setId);
                    Collections.sort(shifts);
                    callback.onSuccess(shifts);
                })
                .addOnFailureListener(error -> {
                    AppLogger.e(TAG, "Erro ao consultar turnos abertos", error);
                    callback.onError(error);
                });
    }

    @Override
    public void getShiftSignups(
            String shiftId,
            String testDataOwnerUid,
            ResultCallback<List<ShiftSignup>> callback
    ) {
        if (isBlank(shiftId)) {
            callback.onError(new IllegalArgumentException("O turno é obrigatório."));
            return;
        }

        String normalizedShiftId = shiftId.trim();
        getSignupCollection(normalizedShiftId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    List<ShiftSignup> signups = mapQuerySnapshot(
                            snapshot,
                            ShiftSignup.class,
                            (signup, documentId) -> {
                                if (isBlank(signup.getUserId())) {
                                    signup.setUserId(documentId);
                                }
                                if (isBlank(signup.getShiftId())) {
                                    signup.setShiftId(normalizedShiftId);
                                }
                            }
                    );
                    loadTestSignups(normalizedShiftId, testDataOwnerUid, signups, callback);
                })
                .addOnFailureListener(error -> {
                    AppLogger.e(TAG, "Erro ao consultar pessoas inscritas no turno", error);
                    callback.onError(error);
                });
    }

    private void loadTestSignups(
            String shiftId,
            String testDataOwnerUid,
            List<ShiftSignup> realSignups,
            ResultCallback<List<ShiftSignup>> callback
    ) {
        if (isBlank(testDataOwnerUid)) {
            callback.onSuccess(realSignups);
            return;
        }

        getFirestore().collection(FirebaseTestDataRepository.COLLECTION)
                .whereEqualTo("source", FirebaseTestDataRepository.SOURCE)
                .whereEqualTo("ownerUid", testDataOwnerUid.trim())
                .get()
                .addOnSuccessListener(snapshot -> {
                    for (QueryDocumentSnapshot document : snapshot) {
                        if (!"signup".equals(document.getString("type"))
                                || !shiftId.equals(document.getString("shiftId"))) {
                            continue;
                        }
                        String userId = document.getString("userId");
                        String displayName = document.getString("displayName");
                        if (!isBlank(userId) && !isBlank(displayName)) {
                            realSignups.add(new ShiftSignup(
                                    userId,
                                    shiftId,
                                    displayName.trim() + " (teste)",
                                    document.get("createdAt")
                            ));
                        }
                    }
                    callback.onSuccess(realSignups);
                })
                .addOnFailureListener(error -> {
                    AppLogger.e(TAG, "Erro ao consultar inscrições de teste do turno", error);
                    callback.onError(error);
                });
    }

    @Override
    public void getSubscribedShiftIds(String userId, List<Shift> shifts, ResultCallback<Set<String>> callback) {
        if (isBlank(userId) || shifts == null || shifts.isEmpty()) {
            callback.onSuccess(Collections.emptySet());
            return;
        }

        String normalizedUid = userId.trim();
        Set<String> candidateShiftIds = new HashSet<>();
        for (Shift shift : shifts) {
            if (shift != null && !isBlank(shift.getId())) {
                candidateShiftIds.add(shift.getId().trim());
            }
        }

        if (candidateShiftIds.isEmpty()) {
            callback.onSuccess(Collections.emptySet());
            return;
        }

        getFirestore().collectionGroup(FirestoreSchema.Signups.SUBCOLLECTION)
                .whereEqualTo(FirestoreSchema.Signups.FIELD_USER_ID, normalizedUid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    Set<String> subscribedIds = new HashSet<>();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        String shiftId = document.getString(FirestoreSchema.Signups.FIELD_SHIFT_ID);
                        if (shiftId != null && candidateShiftIds.contains(shiftId)) {
                            subscribedIds.add(shiftId);
                        }
                    }
                    callback.onSuccess(Collections.unmodifiableSet(subscribedIds));
                })
                .addOnFailureListener(error -> {
                    AppLogger.e(TAG, "Erro ao consultar inscrições do utilizador", error);
                    callback.onError(error);
                });
    }

    @Override
    public void signUp(String shiftId, String userId, String displayName, ResultCallback<Void> callback) {
        if (!ShiftSignup.isValidCandidate(shiftId, userId)
                || isBlank(displayName)
                || displayName.trim().length() > 120) {
            callback.onError(new IllegalArgumentException("Turno, UID e nome do utilizador são obrigatórios."));
            return;
        }

        ShiftSignup signup = new ShiftSignup(
                userId,
                shiftId,
                displayName,
                FieldValue.serverTimestamp()
        );
        DocumentReference shiftRef = getShiftDocument(signup.getShiftId());
        DocumentReference signupRef = getSignupDocument(signup.getShiftId(), signup.getUserId());
        Map<String, Object> payload = buildSignupPayload(signup);

        Task<Void> transactionTask = getFirestore().runTransaction(transaction -> {
            DocumentSnapshot existingSignup = transaction.get(signupRef);
            if (existingSignup.exists()) {
                return null;
            }

            DocumentSnapshot shiftSnapshot = transaction.get(shiftRef);
            if (!shiftSnapshot.exists()) {
                throw new FirebaseFirestoreException(
                        "Este turno já não existe.",
                        FirebaseFirestoreException.Code.NOT_FOUND
                );
            }
            ShiftStatus currentStatus = ShiftStatus.fromFirestoreValue(
                    shiftSnapshot.getString(FirestoreSchema.Shifts.FIELD_STATUS)
            );
            if (!currentStatus.isAcceptingSignups()) {
                throw new FirebaseFirestoreException(
                        "Este turno já se encontra encerrado.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION
                );
            }

            transaction.set(signupRef, payload);
            return null;
        });

        forwardVoidTask(transactionTask, callback);
    }

    @Override
    public void cancelSignUp(String shiftId, String userId, ResultCallback<Void> callback) {
        if (!ShiftSignup.isValidCandidate(shiftId, userId)) {
            callback.onError(new IllegalArgumentException("ShiftId e UID do utilizador são obrigatórios."));
            return;
        }

        String cleanShiftId = shiftId.trim();
        String cleanUserId = userId.trim();
        DocumentReference shiftRef = getShiftDocument(cleanShiftId);
        DocumentReference signupRef = getSignupDocument(cleanShiftId, cleanUserId);

        Task<Void> transactionTask = getFirestore().runTransaction(transaction -> {
            DocumentSnapshot existingSignup = transaction.get(signupRef);
            if (!existingSignup.exists()) {
                return null;
            }

            DocumentSnapshot shiftSnapshot = transaction.get(shiftRef);
            if (!shiftSnapshot.exists()) {
                throw new FirebaseFirestoreException(
                        "Este turno já não existe.",
                        FirebaseFirestoreException.Code.NOT_FOUND
                );
            }
            ShiftStatus currentStatus = ShiftStatus.fromFirestoreValue(
                    shiftSnapshot.getString(FirestoreSchema.Shifts.FIELD_STATUS)
            );
            if (!currentStatus.isAcceptingSignups()) {
                throw new FirebaseFirestoreException(
                        "Não é possível cancelar inscrições num turno encerrado.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION
                );
            }

            transaction.delete(signupRef);
            return null;
        });

        forwardVoidTask(transactionTask, callback);
    }

    public static Map<String, Object> buildSignupPayload(ShiftSignup signup) {
        Map<String, Object> payload = new HashMap<>(4);
        payload.put(FirestoreSchema.Signups.FIELD_USER_ID, signup.getUserId());
        payload.put(FirestoreSchema.Signups.FIELD_SHIFT_ID, signup.getShiftId());
        payload.put(FirestoreSchema.Signups.FIELD_DISPLAY_NAME, signup.getDisplayName());
        payload.put(FirestoreSchema.Signups.FIELD_CREATED_AT, signup.getCreatedAt());
        return payload;
    }

    private DocumentReference getShiftDocument(String shiftId) {
        return getFirestore().collection(FirestoreSchema.Shifts.COLLECTION).document(shiftId);
    }

    private DocumentReference getSignupDocument(String shiftId, String userId) {
        return getSignupCollection(shiftId).document(userId);
    }

    private CollectionReference getSignupCollection(String shiftId) {
        return getShiftDocument(shiftId).collection(FirestoreSchema.Signups.SUBCOLLECTION);
    }
}

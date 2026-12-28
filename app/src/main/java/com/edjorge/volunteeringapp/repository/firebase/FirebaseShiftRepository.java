package com.edjorge.volunteeringapp.repository.firebase;

import androidx.annotation.NonNull;

import com.edjorge.volunteeringapp.domain.ShiftReminderCalculator;
import com.edjorge.volunteeringapp.model.Shift;
import com.edjorge.volunteeringapp.model.ShiftAbsence;
import com.edjorge.volunteeringapp.model.ShiftSignup;
import com.edjorge.volunteeringapp.model.enums.ShiftStatus;
import com.edjorge.volunteeringapp.model.enums.Weekday;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.ShiftRepository;
import com.edjorge.volunteeringapp.util.AppLogger;
import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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
    public void getShiftSignups(String shiftId, ResultCallback<List<ShiftSignup>> callback) {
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
                    callback.onSuccess(signups);
                })
                .addOnFailureListener(error -> {
                    AppLogger.e(TAG, "Erro ao consultar pessoas inscritas no turno", error);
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

    @Override
    public void getSkippedShiftIdsForDate(
            String userId,
            String isoDate,
            List<Shift> shifts,
            ResultCallback<Set<String>> callback
    ) {
        if (isBlank(userId) || !ShiftAbsence.isValidIsoDate(isoDate) || shifts == null || shifts.isEmpty()) {
            callback.onSuccess(Collections.emptySet());
            return;
        }

        String normalizedUid = userId.trim();
        String normalizedDate = isoDate.trim();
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

        getFirestore().collectionGroup(FirestoreSchema.Absences.SUBCOLLECTION)
                .whereEqualTo(FirestoreSchema.Absences.FIELD_USER_ID, normalizedUid)
                .get()
                .addOnSuccessListener(snapshot -> {
                    Set<String> skippedIds = new HashSet<>();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        String docDate = document.getString(FirestoreSchema.Absences.FIELD_DATE);
                        String shiftId = document.getString(FirestoreSchema.Absences.FIELD_SHIFT_ID);
                        if (normalizedDate.equals(docDate)
                                && shiftId != null
                                && candidateShiftIds.contains(shiftId)) {
                            skippedIds.add(shiftId);
                        }
                    }
                    callback.onSuccess(Collections.unmodifiableSet(skippedIds));
                })
                .addOnFailureListener(error -> {
                    AppLogger.e(TAG, "Erro ao consultar ausências pontuais do utilizador", error);
                    callback.onError(error);
                });
    }

    @Override
    public void getShiftAbsencesForDate(String shiftId, String isoDate, ResultCallback<Set<String>> callback) {
        if (isBlank(shiftId) || !ShiftAbsence.isValidIsoDate(isoDate)) {
            callback.onSuccess(Collections.emptySet());
            return;
        }

        String normalizedShiftId = shiftId.trim();
        String normalizedDate = isoDate.trim();
        getAbsenceCollection(normalizedShiftId)
                .whereEqualTo(FirestoreSchema.Absences.FIELD_DATE, normalizedDate)
                .get()
                .addOnSuccessListener(snapshot -> {
                    Set<String> absentUserIds = new HashSet<>();
                    for (DocumentSnapshot document : snapshot.getDocuments()) {
                        String uid = document.getString(FirestoreSchema.Absences.FIELD_USER_ID);
                        if (!isBlank(uid)) {
                            absentUserIds.add(uid.trim());
                        }
                    }
                    callback.onSuccess(Collections.unmodifiableSet(absentUserIds));
                })
                .addOnFailureListener(error -> {
                    AppLogger.e(TAG, "Erro ao consultar ausências do turno", error);
                    callback.onError(error);
                });
    }

    @Override
    public void skipShiftForDate(String shiftId, String userId, String isoDate, ResultCallback<Void> callback) {
        if (!ShiftSignup.isValidCandidate(shiftId, userId) || !ShiftAbsence.isValidIsoDate(isoDate)) {
            callback.onError(new IllegalArgumentException("Turno, utilizador e data são obrigatórios."));
            return;
        }

        String cleanShiftId = shiftId.trim();
        String cleanUserId = userId.trim();
        String cleanDate = isoDate.trim();
        DocumentReference shiftRef = getShiftDocument(cleanShiftId);
        DocumentReference signupRef = getSignupDocument(cleanShiftId, cleanUserId);
        DocumentReference absenceRef = getAbsenceDocument(cleanShiftId, cleanDate, cleanUserId);

        Map<String, Object> payload = new HashMap<>(4);
        payload.put(FirestoreSchema.Absences.FIELD_USER_ID, cleanUserId);
        payload.put(FirestoreSchema.Absences.FIELD_SHIFT_ID, cleanShiftId);
        payload.put(FirestoreSchema.Absences.FIELD_DATE, cleanDate);
        payload.put(FirestoreSchema.Absences.FIELD_CREATED_AT, FieldValue.serverTimestamp());

        Task<Void> transactionTask = getFirestore().runTransaction(transaction -> {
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
            DocumentSnapshot signupSnapshot = transaction.get(signupRef);
            if (!signupSnapshot.exists()) {
                throw new FirebaseFirestoreException(
                        "Precisas de estar inscrito neste turno semanal.",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION
                );
            }
            transaction.set(absenceRef, payload);
            return null;
        });

        forwardVoidTask(transactionTask, callback);
    }

    @Override
    public void undoSkipShiftForDate(String shiftId, String userId, String isoDate, ResultCallback<Void> callback) {
        if (!ShiftSignup.isValidCandidate(shiftId, userId) || !ShiftAbsence.isValidIsoDate(isoDate)) {
            callback.onError(new IllegalArgumentException("Turno, utilizador e data são obrigatórios."));
            return;
        }

        String cleanShiftId = shiftId.trim();
        String cleanUserId = userId.trim();
        String cleanDate = isoDate.trim();
        DocumentReference shiftRef = getShiftDocument(cleanShiftId);
        DocumentReference absenceRef = getAbsenceDocument(cleanShiftId, cleanDate, cleanUserId);

        Task<Void> transactionTask = getFirestore().runTransaction(transaction -> {
            DocumentSnapshot existing = transaction.get(absenceRef);
            if (!existing.exists()) {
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
            transaction.delete(absenceRef);
            return null;
        });

        forwardVoidTask(transactionTask, callback);
    }

    @Override
    public void createShift(Weekday weekday, String inicio, ShiftStatus status, ResultCallback<String> callback) {
        if (weekday == null || status == null || ShiftReminderCalculator.parseStartHourMinute(inicio) == null) {
            callback.onError(new IllegalArgumentException("Dia da semana, hora (HH:mm) e estado são obrigatórios."));
            return;
        }

        Map<String, Object> payload = new HashMap<>(3);
        payload.put(FirestoreSchema.Shifts.FIELD_WEEKDAY, weekday.getFirestoreValue());
        payload.put(FirestoreSchema.Shifts.FIELD_START_TIME, inicio.trim());
        payload.put(FirestoreSchema.Shifts.FIELD_STATUS, status.getFirestoreValue());

        getFirestore().collection(FirestoreSchema.Shifts.COLLECTION)
                .add(payload)
                .addOnSuccessListener(docRef -> callback.onSuccess(docRef.getId()))
                .addOnFailureListener(error -> {
                    AppLogger.e(TAG, "Erro ao criar turno", error);
                    callback.onError(error);
                });
    }

    @Override
    public void updateShiftStatus(String shiftId, ShiftStatus newStatus, ResultCallback<Void> callback) {
        if (isBlank(shiftId) || newStatus == null) {
            callback.onError(new IllegalArgumentException("Turno e novo estado são obrigatórios."));
            return;
        }

        Task<Void> task = getShiftDocument(shiftId.trim())
                .update(FirestoreSchema.Shifts.FIELD_STATUS, newStatus.getFirestoreValue());
        forwardVoidTask(task, callback);
    }

    @Override
    public void deleteShift(String shiftId, ResultCallback<Void> callback) {
        if (isBlank(shiftId)) {
            callback.onError(new IllegalArgumentException("O turno é obrigatório."));
            return;
        }

        Task<Void> task = getShiftDocument(shiftId.trim()).delete();
        forwardVoidTask(task, callback);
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

    private CollectionReference getAbsenceCollection(String shiftId) {
        return getShiftDocument(shiftId).collection(FirestoreSchema.Absences.SUBCOLLECTION);
    }

    private DocumentReference getAbsenceDocument(String shiftId, String isoDate, String userId) {
        return getAbsenceCollection(shiftId).document(ShiftAbsence.buildDocumentId(isoDate, userId));
    }
}

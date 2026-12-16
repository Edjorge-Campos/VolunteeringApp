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
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.ArrayList;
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
    public void getSubscribedShiftIds(String userId, List<Shift> shifts, ResultCallback<Set<String>> callback) {
        if (isBlank(userId) || shifts == null || shifts.isEmpty()) {
            callback.onSuccess(Collections.emptySet());
            return;
        }

        String normalizedUid = userId.trim();
        List<String> candidateShiftIds = new ArrayList<>();
        List<Task<DocumentSnapshot>> lookupTasks = new ArrayList<>();

        for (Shift shift : shifts) {
            if (shift != null && !isBlank(shift.getId())) {
                String shiftId = shift.getId().trim();
                candidateShiftIds.add(shiftId);
                lookupTasks.add(getSignupDocument(shiftId, normalizedUid).get());
            }
        }

        if (lookupTasks.isEmpty()) {
            callback.onSuccess(Collections.emptySet());
            return;
        }

        Tasks.whenAllComplete(lookupTasks)
                .addOnCompleteListener(allTasks -> {
                    Set<String> subscribedIds = new HashSet<>();
                    for (int i = 0; i < lookupTasks.size(); i++) {
                        Task<DocumentSnapshot> task = lookupTasks.get(i);
                        if (task.isSuccessful() && task.getResult() != null && task.getResult().exists()) {
                            subscribedIds.add(candidateShiftIds.get(i));
                        } else if (!task.isSuccessful()) {
                            AppLogger.w(TAG, "Falha ao verificar inscrição em turno", task.getException());
                        }
                    }
                    callback.onSuccess(Collections.unmodifiableSet(subscribedIds));
                });
    }

    @Override
    public void signUp(String shiftId, String userId, ResultCallback<Void> callback) {
        if (!ShiftSignup.isValidCandidate(shiftId, userId)) {
            callback.onError(new IllegalArgumentException("ShiftId e UID do utilizador são obrigatórios."));
            return;
        }

        ShiftSignup signup = new ShiftSignup(userId, shiftId, FieldValue.serverTimestamp());
        DocumentReference shiftRef = getShiftDocument(signup.getShiftId());
        DocumentReference signupRef = getSignupDocument(signup.getShiftId(), signup.getUserId());
        Map<String, Object> payload = buildSignupPayload(signup);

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

            DocumentSnapshot existingSignup = transaction.get(signupRef);
            if (existingSignup.exists()) {
                throw new FirebaseFirestoreException(
                        "Já está inscrito neste turno.",
                        FirebaseFirestoreException.Code.ALREADY_EXISTS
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

            DocumentSnapshot existingSignup = transaction.get(signupRef);
            if (!existingSignup.exists()) {
                throw new FirebaseFirestoreException(
                        "Não existe inscrição ativa para cancelar.",
                        FirebaseFirestoreException.Code.NOT_FOUND
                );
            }

            transaction.delete(signupRef);
            return null;
        });

        forwardVoidTask(transactionTask, callback);
    }

    public static Map<String, Object> buildSignupPayload(ShiftSignup signup) {
        Map<String, Object> payload = new HashMap<>(3);
        payload.put(FirestoreSchema.Signups.FIELD_USER_ID, signup.getUserId());
        payload.put(FirestoreSchema.Signups.FIELD_SHIFT_ID, signup.getShiftId());
        payload.put(FirestoreSchema.Signups.FIELD_CREATED_AT, signup.getCreatedAt());
        return payload;
    }

    private DocumentReference getShiftDocument(String shiftId) {
        return getFirestore().collection(FirestoreSchema.Shifts.COLLECTION).document(shiftId);
    }

    private DocumentReference getSignupDocument(String shiftId, String userId) {
        return getShiftDocument(shiftId)
                .collection(FirestoreSchema.Signups.SUBCOLLECTION)
                .document(userId);
    }
}

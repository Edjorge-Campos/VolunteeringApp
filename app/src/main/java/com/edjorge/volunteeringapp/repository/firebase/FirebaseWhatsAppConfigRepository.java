package com.edjorge.volunteeringapp.repository.firebase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.edjorge.volunteeringapp.domain.WhatsAppPairingValidator;
import com.edjorge.volunteeringapp.model.WhatsAppBotStatus;
import com.edjorge.volunteeringapp.model.WhatsAppExecutionLog;
import com.edjorge.volunteeringapp.model.WhatsAppGroup;
import com.edjorge.volunteeringapp.model.WhatsAppGroupMember;
import com.edjorge.volunteeringapp.model.enums.WhatsAppSessionState;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.WhatsAppConfigRepository;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class FirebaseWhatsAppConfigRepository extends BaseFirestoreRepository
        implements WhatsAppConfigRepository {

    public FirebaseWhatsAppConfigRepository() {
        super();
    }

    public FirebaseWhatsAppConfigRepository(@NonNull FirebaseFirestore firestore) {
        super(firestore);
    }

    @Override
    public ListenerHandle observeStatus(ResultCallback<WhatsAppBotStatus> callback) {
        ListenerRegistration registration = getFirestore()
                .collection(FirestoreSchema.WhatsAppConfig.COLLECTION)
                .document(FirestoreSchema.WhatsAppConfig.DOC_STATUS)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        callback.onError(error);
                        return;
                    }
                    if (snapshot == null || !snapshot.exists()) {
                        callback.onSuccess(WhatsAppBotStatus.offline());
                        return;
                    }
                    callback.onSuccess(parseStatus(snapshot));
                });

        return registration::remove;
    }

    @Override
    public void getLatestExecutionLog(ResultCallback<WhatsAppExecutionLog> callback) {
        getFirestore()
                .collection(FirestoreSchema.WhatsAppLogs.COLLECTION)
                .orderBy(FirestoreSchema.WhatsAppLogs.FIELD_DATE, Query.Direction.DESCENDING)
                .limit(1)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.isEmpty()) {
                        callback.onSuccess(null);
                        return;
                    }
                    DocumentSnapshot doc = snapshot.getDocuments().get(0);
                    String date = stringOrEmpty(doc.getString(FirestoreSchema.WhatsAppLogs.FIELD_DATE));
                    if (date.isEmpty()) {
                        date = doc.getId();
                    }
                    String status = stringOrEmpty(doc.getString(FirestoreSchema.WhatsAppLogs.FIELD_STATUS));
                    Long mentionsLong = doc.getLong(FirestoreSchema.WhatsAppLogs.FIELD_TOTAL_MENTIONS);
                    int totalMentions = mentionsLong == null ? 0 : mentionsLong.intValue();
                    String detail = stringOrEmpty(doc.getString(FirestoreSchema.WhatsAppLogs.FIELD_DETAIL));
                    callback.onSuccess(new WhatsAppExecutionLog(date, status, totalMentions, detail));
                })
                .addOnFailureListener(callback::onError);
    }

    @Override
    public void saveSelectedGroup(
            WhatsAppGroup group,
            String updatedByUid,
            ResultCallback<Void> callback
    ) {
        if (group == null || isBlank(group.getId())) {
            callback.onError(new IllegalArgumentException("Selecione um grupo WhatsApp válido."));
            return;
        }
        if (isBlank(updatedByUid)) {
            callback.onError(new IllegalArgumentException("Sessão inválida. Inicie sessão primeiro."));
            return;
        }

        Map<String, Object> payload = new HashMap<>(4);
        payload.put(FirestoreSchema.WhatsAppConfig.FIELD_GROUP_ID, group.getId().trim());
        payload.put(FirestoreSchema.WhatsAppConfig.FIELD_GROUP_NAME, truncate(group.getName(), 150));
        payload.put(FirestoreSchema.WhatsAppConfig.FIELD_UPDATED_BY, updatedByUid.trim());
        payload.put(FirestoreSchema.WhatsAppConfig.FIELD_UPDATED_AT, FieldValue.serverTimestamp());

        forwardVoidTask(
                getFirestore()
                        .collection(FirestoreSchema.WhatsAppConfig.COLLECTION)
                        .document(FirestoreSchema.WhatsAppConfig.DOC_SETTINGS)
                        .set(payload),
                callback
        );
    }

    @Override
    public void sendCommand(
            String action,
            String phoneNumber,
            String requestedByUid,
            ResultCallback<String> callback
    ) {
        if (isBlank(action)) {
            callback.onError(new IllegalArgumentException("Ação inválida."));
            return;
        }
        if (isBlank(requestedByUid)) {
            callback.onError(new IllegalArgumentException("Sessão inválida. Inicie sessão primeiro."));
            return;
        }

        String requestId = UUID.randomUUID().toString();
        String safePhone = ACTION_REQUEST_PAIRING_CODE.equals(action)
                ? stringOrEmpty(phoneNumber)
                : "";

        Map<String, Object> payload = new HashMap<>(5);
        payload.put(FirestoreSchema.WhatsAppConfig.FIELD_REQUEST_ID, requestId);
        payload.put(FirestoreSchema.WhatsAppConfig.FIELD_ACTION, action);
        payload.put(FirestoreSchema.WhatsAppConfig.FIELD_PHONE_NUMBER, safePhone);
        payload.put(FirestoreSchema.WhatsAppConfig.FIELD_REQUESTED_BY, requestedByUid.trim());
        payload.put(FirestoreSchema.WhatsAppConfig.FIELD_REQUESTED_AT, FieldValue.serverTimestamp());

        getFirestore()
                .collection(FirestoreSchema.WhatsAppConfig.COLLECTION)
                .document(FirestoreSchema.WhatsAppConfig.DOC_COMMAND)
                .set(payload)
                .addOnSuccessListener(unused -> callback.onSuccess(requestId))
                .addOnFailureListener(callback::onError);
    }

    @Override
    public void sendDirectTestMessage(
            String phoneNumber,
            String message,
            String requestedByUid,
            ResultCallback<String> callback
    ) {
        String normalizedPhone;
        try {
            normalizedPhone = WhatsAppPairingValidator.normalizePhoneForPairing(phoneNumber);
        } catch (IllegalArgumentException error) {
            callback.onError(error);
            return;
        }
        String cleanMessage = stringOrEmpty(message);
        if (cleanMessage.isEmpty()) {
            callback.onError(new IllegalArgumentException("Indique a mensagem de teste a enviar."));
            return;
        }
        if (cleanMessage.length() > 500) {
            callback.onError(new IllegalArgumentException("A mensagem não pode ultrapassar 500 caracteres."));
            return;
        }
        if (isBlank(requestedByUid)) {
            callback.onError(new IllegalArgumentException("Sessão inválida. Inicie sessão primeiro."));
            return;
        }

        String requestId = UUID.randomUUID().toString();
        Map<String, Object> payload = new HashMap<>(6);
        payload.put(FirestoreSchema.WhatsAppConfig.FIELD_REQUEST_ID, requestId);
        payload.put(FirestoreSchema.WhatsAppConfig.FIELD_ACTION, ACTION_SEND_TEST_DIRECT_MESSAGE);
        payload.put(FirestoreSchema.WhatsAppConfig.FIELD_PHONE_NUMBER, normalizedPhone);
        payload.put(FirestoreSchema.WhatsAppConfig.FIELD_MESSAGE, cleanMessage);
        payload.put(FirestoreSchema.WhatsAppConfig.FIELD_REQUESTED_BY, requestedByUid.trim());
        payload.put(FirestoreSchema.WhatsAppConfig.FIELD_REQUESTED_AT, FieldValue.serverTimestamp());

        getFirestore()
                .collection(FirestoreSchema.WhatsAppConfig.COLLECTION)
                .document(FirestoreSchema.WhatsAppConfig.DOC_COMMAND)
                .set(payload)
                .addOnSuccessListener(unused -> callback.onSuccess(requestId))
                .addOnFailureListener(callback::onError);
    }

    private WhatsAppBotStatus parseStatus(@NonNull DocumentSnapshot snapshot) {
        boolean botOnline = Boolean.TRUE.equals(
                snapshot.getBoolean(FirestoreSchema.WhatsAppConfig.FIELD_BOT_ONLINE)
        );
        WhatsAppSessionState sessionState = WhatsAppSessionState.fromRaw(
                snapshot.getString(FirestoreSchema.WhatsAppConfig.FIELD_SESSION_STATE)
        );
        Timestamp heartbeat = snapshot.getTimestamp(FirestoreSchema.WhatsAppConfig.FIELD_LAST_HEARTBEAT);
        long heartbeatMillis = heartbeat == null ? 0L : heartbeat.toDate().getTime();

        return new WhatsAppBotStatus(
                botOnline,
                sessionState,
                snapshot.getString(FirestoreSchema.WhatsAppConfig.FIELD_CONNECTED_PHONE),
                snapshot.getString(FirestoreSchema.WhatsAppConfig.FIELD_QR_BASE64),
                snapshot.getString(FirestoreSchema.WhatsAppConfig.FIELD_PAIRING_CODE),
                snapshot.getString(FirestoreSchema.WhatsAppConfig.FIELD_PAIRING_PHONE),
                snapshot.getString(FirestoreSchema.WhatsAppConfig.FIELD_PAIRING_ERROR),
                snapshot.getString(FirestoreSchema.WhatsAppConfig.FIELD_SELECTED_GROUP_ID),
                snapshot.getString(FirestoreSchema.WhatsAppConfig.FIELD_SELECTED_GROUP_NAME),
                parseGroups(snapshot.get(FirestoreSchema.WhatsAppConfig.FIELD_GROUPS)),
                parseMembers(snapshot.get(FirestoreSchema.WhatsAppConfig.FIELD_GROUP_MEMBERS)),
                snapshot.getString(FirestoreSchema.WhatsAppConfig.FIELD_LAST_COMMAND_ID),
                snapshot.getString(FirestoreSchema.WhatsAppConfig.FIELD_LAST_COMMAND_STATUS),
                snapshot.getString(FirestoreSchema.WhatsAppConfig.FIELD_LAST_COMMAND_MESSAGE),
                heartbeatMillis
        );
    }

    private List<WhatsAppGroup> parseGroups(@Nullable Object raw) {
        if (!(raw instanceof List<?>)) {
            return Collections.emptyList();
        }
        List<?> items = (List<?>) raw;
        List<WhatsAppGroup> groups = new ArrayList<>(items.size());
        for (Object item : items) {
            if (!(item instanceof Map<?, ?>)) {
                continue;
            }
            Map<?, ?> map = (Map<?, ?>) item;
            String id = objectToString(map.get("id"));
            String name = objectToString(map.get("name"));
            if (!id.isEmpty()) {
                groups.add(new WhatsAppGroup(id, name));
            }
        }
        return groups;
    }

    private List<WhatsAppGroupMember> parseMembers(@Nullable Object raw) {
        if (!(raw instanceof List<?>)) {
            return Collections.emptyList();
        }
        List<?> items = (List<?>) raw;
        List<WhatsAppGroupMember> members = new ArrayList<>(items.size());
        for (Object item : items) {
            if (!(item instanceof Map<?, ?>)) {
                continue;
            }
            Map<?, ?> map = (Map<?, ?>) item;
            String whatsappId = objectToString(map.get("whatsappId"));
            String displayName = objectToString(map.get("displayName"));
            String phone = objectToString(map.get("phone"));
            if (!whatsappId.isEmpty()) {
                members.add(new WhatsAppGroupMember(whatsappId, displayName, phone));
            }
        }
        return members;
    }

    private static String objectToString(@Nullable Object value) {
        return value == null ? "" : value.toString().trim();
    }

    private static String stringOrEmpty(@Nullable String value) {
        return value == null ? "" : value.trim();
    }

    private static String truncate(@Nullable String value, int maxLength) {
        String safe = stringOrEmpty(value);
        return safe.length() <= maxLength ? safe : safe.substring(0, maxLength);
    }
}

package org.example.bday_bot_whatsapp.service;

import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.FieldValue;
import com.google.cloud.firestore.Firestore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

final class BridgeStatusPublisher {

    private static final Logger log = LoggerFactory.getLogger(BridgeStatusPublisher.class);

    record StatusSnapshot(
            boolean botOnline,
            String sessionState,
            String connectedPhone,
            String qrBase64,
            String pairingCode,
            String pairingPhone,
            String pairingError,
            String selectedGroupId,
            String selectedGroupName,
            List<WahaService.WhatsAppGroup> groups,
            List<WahaService.GroupMember> groupMembers,
            String lastCommandId,
            String lastCommandStatus,
            String lastCommandMessage
    ) {
    }

    private final Firestore firestore;
    private final String configCollection;
    private final String statusDocumentId;
    private final long heartbeatIntervalMs;

    private String lastPublishedSignature = "";
    private long lastPublishMillis = 0L;

    BridgeStatusPublisher(
            Firestore firestore,
            String configCollection,
            String statusDocumentId,
            long heartbeatIntervalMs
    ) {
        this.firestore = firestore;
        this.configCollection = configCollection;
        this.statusDocumentId = statusDocumentId;
        this.heartbeatIntervalMs = heartbeatIntervalMs;
    }

    boolean publish(StatusSnapshot snapshot, boolean force) {
        List<Map<String, Object>> serializedGroups = new ArrayList<>(snapshot.groups().size());
        for (WahaService.WhatsAppGroup group : snapshot.groups()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", group.id());
            item.put("name", group.name());
            serializedGroups.add(item);
        }

        List<Map<String, Object>> serializedMembers = new ArrayList<>(snapshot.groupMembers().size());
        for (WahaService.GroupMember member : snapshot.groupMembers()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("whatsappId", member.whatsappId());
            item.put("displayName", member.displayName());
            item.put("phone", member.phone());
            serializedMembers.add(item);
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("botOnline", snapshot.botOnline());
        payload.put("sessionState", WahaPayloadParser.nonNull(snapshot.sessionState()));
        payload.put("connectedPhone", WahaPayloadParser.nonNull(snapshot.connectedPhone()));
        payload.put("qrBase64", WahaPayloadParser.nonNull(snapshot.qrBase64()));
        payload.put("pairingCode", WahaPayloadParser.nonNull(snapshot.pairingCode()));
        payload.put("pairingPhone", WahaPayloadParser.nonNull(snapshot.pairingPhone()));
        payload.put("pairingError", WahaPayloadParser.nonNull(snapshot.pairingError()));
        payload.put("selectedGroupId", WahaPayloadParser.nonNull(snapshot.selectedGroupId()));
        payload.put("selectedGroupName", WahaPayloadParser.nonNull(snapshot.selectedGroupName()));
        payload.put("groups", serializedGroups);
        payload.put("groupMembers", serializedMembers);
        payload.put("lastCommandId", WahaPayloadParser.nonNull(snapshot.lastCommandId()));
        payload.put("lastCommandStatus", WahaPayloadParser.nonNull(snapshot.lastCommandStatus()));
        payload.put("lastCommandMessage", WahaPayloadParser.nonNull(snapshot.lastCommandMessage()));

        String signature = payload.toString();
        long now = System.currentTimeMillis();
        if (!force && signature.equals(lastPublishedSignature) && (now - lastPublishMillis) < heartbeatIntervalMs) {
            return true;
        }

        payload.put("lastHeartbeat", FieldValue.serverTimestamp());
        payload.put("updatedAt", FieldValue.serverTimestamp());

        try {
            statusRef().set(payload).get();
            lastPublishedSignature = signature;
            lastPublishMillis = now;
            return true;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("Publicação de estado em whatsapp_config/status interrompida.", exception);
            return false;
        } catch (ExecutionException exception) {
            log.warn("Não foi possível publicar estado em whatsapp_config/status.", exception.getCause());
            return false;
        }
    }

    static String formatConnectedIdentity(WahaService.SessionInfo info) {
        if (info == null) {
            return "";
        }
        String phone = "";
        String meId = WahaPayloadParser.nonNull(info.meId());
        if (meId.endsWith("@c.us") || meId.endsWith("@s.whatsapp.net")) {
            phone = meId.substring(0, meId.indexOf('@')).replaceAll("[^0-9]", "");
        }
        String pushName = WahaPayloadParser.nonNull(info.mePushName());
        if (!pushName.isBlank() && !phone.isBlank()) {
            return pushName + " (+" + phone + ")";
        }
        if (!phone.isBlank()) {
            return "+" + phone;
        }
        return pushName;
    }

    static String safeFriendlyMessage(String message, String fallback) {
        if (message == null || message.isBlank()) {
            return fallback;
        }
        String trimmed = message.trim();
        if (trimmed.contains("http://") || trimmed.contains("https://")) {
            return fallback;
        }
        return trimmed.length() <= 220 ? trimmed : trimmed.substring(0, 220);
    }

    private DocumentReference statusRef() {
        return firestore.collection(configCollection).document(statusDocumentId);
    }
}

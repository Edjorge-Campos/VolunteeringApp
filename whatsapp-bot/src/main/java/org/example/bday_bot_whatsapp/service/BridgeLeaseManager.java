package org.example.bday_bot_whatsapp.service;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.FieldValue;
import com.google.cloud.firestore.Firestore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;

final class BridgeLeaseManager {

    private static final Logger log = LoggerFactory.getLogger(BridgeLeaseManager.class);

    private final Firestore firestore;
    private final String configCollection;
    private final String leaseDocumentId;
    private final String instanceId;
    private final long leaseDurationSeconds;

    BridgeLeaseManager(
            Firestore firestore,
            String configCollection,
            String leaseDocumentId,
            String instanceId,
            long leaseDurationSeconds
    ) {
        this.firestore = firestore;
        this.configCollection = configCollection;
        this.leaseDocumentId = leaseDocumentId;
        this.instanceId = instanceId;
        this.leaseDurationSeconds = leaseDurationSeconds;
    }

    boolean renewLease() {
        try {
            return firestore.runTransaction(transaction -> {
                DocumentReference leaseRef = leaseRef();
                DocumentSnapshot lease = transaction.get(leaseRef).get();
                Timestamp leaseUntil = lease.getTimestamp("leaseUntil");
                String ownerId = WahaPayloadParser.nonNull(lease.getString("ownerId"));
                Instant now = Instant.now();
                if (leaseUntil != null
                        && leaseUntil.toDate().toInstant().isAfter(now)
                        && !instanceId.equals(ownerId)) {
                    return false;
                }

                Map<String, Object> payload = new HashMap<>();
                payload.put("ownerId", instanceId);
                payload.put("leaseUntil", Timestamp.ofTimeSecondsAndNanos(
                        now.plusSeconds(leaseDurationSeconds).getEpochSecond(),
                        0
                ));
                payload.put("updatedAt", FieldValue.serverTimestamp());
                transaction.set(leaseRef, payload);
                return true;
            }).get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("Renovação do lease do bridge WhatsApp interrompida.", exception);
            return false;
        } catch (ExecutionException exception) {
            log.warn("Não foi possível adquirir/renovar o lease do bridge WhatsApp.", exception.getCause());
            return false;
        }
    }

    void releaseLease() {
        try {
            firestore.runTransaction(transaction -> {
                DocumentReference leaseRef = leaseRef();
                DocumentSnapshot lease = transaction.get(leaseRef).get();
                if (instanceId.equals(lease.getString("ownerId"))) {
                    transaction.delete(leaseRef);
                }
                return null;
            }).get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("Libertação do lease do bridge WhatsApp interrompida.", exception);
        } catch (ExecutionException exception) {
            log.warn("Não foi possível libertar o lease do bridge WhatsApp.", exception.getCause());
        }
    }

    private DocumentReference leaseRef() {
        return firestore.collection(configCollection).document(leaseDocumentId);
    }
}

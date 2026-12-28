package com.example.primeiraapp.repository;

import com.example.primeiraapp.model.WhatsAppBotStatus;
import com.example.primeiraapp.model.WhatsAppExecutionLog;
import com.example.primeiraapp.model.WhatsAppGroup;

/**
 * Contrato de comunicação com o serviço {@code whatsapp-bot} através do Cloud Firestore.
 */
public interface WhatsAppConfigRepository {

    String ACTION_START_QR = "START_QR";
    String ACTION_REQUEST_PAIRING_CODE = "REQUEST_PAIRING_CODE";
    String ACTION_REFRESH_GROUPS = "REFRESH_GROUPS";
    String ACTION_SEND_TEST_MESSAGE = "SEND_TEST_MESSAGE";
    String ACTION_LOGOUT_WHATSAPP = "LOGOUT_WHATSAPP";

    interface ListenerHandle {
        void remove();
    }

    ListenerHandle observeStatus(ResultCallback<WhatsAppBotStatus> callback);

    void getLatestExecutionLog(ResultCallback<WhatsAppExecutionLog> callback);

    void saveSelectedGroup(WhatsAppGroup group, String updatedByUid, ResultCallback<Void> callback);

    void sendCommand(
            String action,
            String phoneNumber,
            String requestedByUid,
            ResultCallback<String> callback
    );
}

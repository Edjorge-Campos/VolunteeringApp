package com.example.primeiraapp.model;

import com.example.primeiraapp.model.enums.WhatsAppSessionState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Estado em tempo real do serviço {@code whatsapp-bot} publicado em {@code whatsapp_config/status}.
 */
public final class WhatsAppBotStatus {

    public static final long OFFLINE_THRESHOLD_MS = 90_000L;

    private final boolean botOnline;
    private final WhatsAppSessionState sessionState;
    private final String connectedPhone;
    private final String qrBase64;
    private final String pairingCode;
    private final String pairingPhone;
    private final String pairingError;
    private final String selectedGroupId;
    private final String selectedGroupName;
    private final List<WhatsAppGroup> groups;
    private final List<WhatsAppGroupMember> groupMembers;
    private final String lastCommandId;
    private final String lastCommandStatus;
    private final String lastCommandMessage;
    private final long lastHeartbeatMillis;

    public WhatsAppBotStatus(
            boolean botOnline,
            WhatsAppSessionState sessionState,
            String connectedPhone,
            String qrBase64,
            String pairingCode,
            String pairingPhone,
            String pairingError,
            String selectedGroupId,
            String selectedGroupName,
            List<WhatsAppGroup> groups,
            List<WhatsAppGroupMember> groupMembers,
            String lastCommandId,
            String lastCommandStatus,
            String lastCommandMessage,
            long lastHeartbeatMillis
    ) {
        this.botOnline = botOnline;
        this.sessionState = sessionState == null ? WhatsAppSessionState.UNKNOWN : sessionState;
        this.connectedPhone = nonNull(connectedPhone);
        this.qrBase64 = nonNull(qrBase64);
        this.pairingCode = nonNull(pairingCode);
        this.pairingPhone = nonNull(pairingPhone);
        this.pairingError = nonNull(pairingError);
        this.selectedGroupId = nonNull(selectedGroupId);
        this.selectedGroupName = nonNull(selectedGroupName);
        this.groups = groups == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(groups));
        this.groupMembers = groupMembers == null
                ? Collections.emptyList()
                : Collections.unmodifiableList(new ArrayList<>(groupMembers));
        this.lastCommandId = nonNull(lastCommandId);
        this.lastCommandStatus = nonNull(lastCommandStatus);
        this.lastCommandMessage = nonNull(lastCommandMessage);
        this.lastHeartbeatMillis = lastHeartbeatMillis;
    }

    public static WhatsAppBotStatus offline() {
        return new WhatsAppBotStatus(
                false,
                WhatsAppSessionState.OFFLINE,
                "",
                "",
                "",
                "",
                "",
                "",
                "",
                Collections.emptyList(),
                Collections.emptyList(),
                "",
                "",
                "",
                0L
        );
    }

    public boolean isBotOnline() {
        return botOnline;
    }

    public WhatsAppSessionState getSessionState() {
        return sessionState;
    }

    public String getConnectedPhone() {
        return connectedPhone;
    }

    public String getQrBase64() {
        return qrBase64;
    }

    public String getPairingCode() {
        return pairingCode;
    }

    public String getPairingPhone() {
        return pairingPhone;
    }

    public String getPairingError() {
        return pairingError;
    }

    public String getSelectedGroupId() {
        return selectedGroupId;
    }

    public String getSelectedGroupName() {
        return selectedGroupName;
    }

    public List<WhatsAppGroup> getGroups() {
        return groups;
    }

    public List<WhatsAppGroupMember> getGroupMembers() {
        return groupMembers;
    }

    public String getLastCommandId() {
        return lastCommandId;
    }

    public String getLastCommandStatus() {
        return lastCommandStatus;
    }

    public String getLastCommandMessage() {
        return lastCommandMessage;
    }

    public long getLastHeartbeatMillis() {
        return lastHeartbeatMillis;
    }

    public boolean isServerReachable(long nowMillis) {
        return botOnline
                && lastHeartbeatMillis > 0L
                && (nowMillis - lastHeartbeatMillis) <= OFFLINE_THRESHOLD_MS;
    }

    public WhatsAppSessionState getEffectiveState(long nowMillis) {
        return isServerReachable(nowMillis) ? sessionState : WhatsAppSessionState.OFFLINE;
    }

    public boolean hasSelectedGroup() {
        return !selectedGroupId.isEmpty();
    }

    public boolean hasQrCode() {
        return !qrBase64.isEmpty();
    }

    public boolean hasPairingCode() {
        return !pairingCode.isEmpty();
    }

    public String getDisplayGroupName() {
        return !selectedGroupName.isEmpty() ? selectedGroupName : selectedGroupId;
    }

    private static String nonNull(String value) {
        return value == null ? "" : value.trim();
    }
}

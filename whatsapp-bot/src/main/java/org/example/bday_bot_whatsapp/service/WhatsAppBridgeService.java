package org.example.bday_bot_whatsapp.service;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.FieldValue;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.ListenerRegistration;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
@ConditionalOnBean(Firestore.class)
@ConditionalOnProperty(name = "app.firebase.bridge-enabled", havingValue = "true", matchIfMissing = true)
public class WhatsAppBridgeService {

    private static final Logger log = LoggerFactory.getLogger(WhatsAppBridgeService.class);

    static final String DOC_STATUS = "status";
    static final String DOC_SETTINGS = "settings";
    static final String DOC_COMMAND = "command";
    static final long COMMAND_MAX_AGE_SECONDS = 300L;
    private static final long GROUPS_REFRESH_INTERVAL_MS = 300_000L;
    private static final long AUTO_RECOVERY_COOLDOWN_MS = 60_000L;
    private static final long DEFAULT_WAIT_FOR_QR_TIMEOUT_MS = 15_000L;
    private static final long DEFAULT_WAIT_POLL_INTERVAL_MS = 1_000L;

    private final Firestore firestore;
    private final WahaService wahaService;
    private final String configCollection;
    private final long heartbeatIntervalMs;
    private final ExecutorService executor;
    private final AtomicBoolean syncQueued = new AtomicBoolean(false);

    long waitForQrTimeoutMs = DEFAULT_WAIT_FOR_QR_TIMEOUT_MS;
    long waitPollIntervalMs = DEFAULT_WAIT_POLL_INTERVAL_MS;

    private ListenerRegistration settingsListener;
    private ListenerRegistration commandListener;

    private boolean initialized = false;
    private long lastAutoRecoveryMillis = 0L;
    private String sessionState = "STARTING";
    private String connectedPhone = "";
    private String qrBase64 = "";
    private String pairingCode = "";
    private String pairingPhone = "";
    private String pairingError = "";
    private String selectedGroupName = "";
    private List<WahaService.WhatsAppGroup> groups = List.of();
    private List<WahaService.GroupMember> groupMembers = List.of();
    private String lastHandledCommandId = "";
    private String lastCommandStatus = "";
    private String lastCommandMessage = "";
    private String lastSyncedGroupId = "";
    private long lastGroupsRefreshMillis = 0L;
    private String lastPublishedSignature = "";
    private long lastPublishMillis = 0L;

    public WhatsAppBridgeService(
            Firestore firestore,
            WahaService wahaService,
            @Value("${app.firebase.config-collection:whatsapp_config}") String configCollection,
            @Value("${app.waha.heartbeat-interval-seconds:25}") long heartbeatIntervalSeconds
    ) {
        this.firestore = firestore;
        this.wahaService = wahaService;
        this.configCollection = configCollection;
        this.heartbeatIntervalMs = Math.max(5L, heartbeatIntervalSeconds) * 1000L;
        this.executor = Executors.newSingleThreadExecutor(runnable -> {
            Thread thread = new Thread(runnable, "whatsapp-bridge");
            thread.setDaemon(true);
            return thread;
        });
    }

    @EventListener(ApplicationReadyEvent.class)
    public void iniciar() {
        executor.submit(() -> {
            carregarEstadoInicial();
            registarListeners();
            initialized = true;
            sincronizarEstado(true);
        });
    }

    @PreDestroy
    public void parar() {
        if (settingsListener != null) {
            settingsListener.remove();
        }
        if (commandListener != null) {
            commandListener.remove();
        }
        try {
            publicarEstadoInterno(false, true);
        } catch (RuntimeException exception) {
            log.debug("Não foi possível marcar o bot como offline no encerramento.", exception);
        }
        executor.shutdownNow();
    }

    @Scheduled(fixedDelayString = "${app.waha.sync-interval-ms:5000}")
    public void agendarSincronizacao() {
        if (!initialized || !syncQueued.compareAndSet(false, true)) {
            return;
        }
        executor.submit(() -> {
            try {
                sincronizarEstado(false);
            } finally {
                syncQueued.set(false);
            }
        });
    }

    private void carregarEstadoInicial() {
        try {
            DocumentSnapshot settingsSnap = docRef(DOC_SETTINGS).get().get();
            if (settingsSnap.exists()) {
                aplicarSettings(settingsSnap, false);
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("Leitura inicial de whatsapp_config/settings interrompida.", exception);
        } catch (ExecutionException exception) {
            log.warn("Não foi possível ler whatsapp_config/settings no arranque.", exception.getCause());
        }

        try {
            DocumentSnapshot statusSnap = docRef(DOC_STATUS).get().get();
            if (statusSnap.exists()) {
                String savedCommandId = nonNull(statusSnap.getString("lastCommandId"));
                if (!savedCommandId.isBlank()) {
                    lastHandledCommandId = savedCommandId;
                }
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("Leitura inicial de whatsapp_config/status interrompida.", exception);
        } catch (ExecutionException exception) {
            log.warn("Não foi possível ler whatsapp_config/status no arranque.", exception.getCause());
        }
    }

    private void registarListeners() {
        settingsListener = docRef(DOC_SETTINGS).addSnapshotListener((snapshot, error) -> {
            if (error != null || snapshot == null || !snapshot.exists()) {
                return;
            }
            executor.submit(() -> aplicarSettings(snapshot, true));
        });

        commandListener = docRef(DOC_COMMAND).addSnapshotListener((snapshot, error) -> {
            if (error != null || snapshot == null || !snapshot.exists()) {
                return;
            }
            String requestId = nonNull(snapshot.getString("requestId"));
            String action = nonNull(snapshot.getString("action"));
            String phoneNumber = nonNull(snapshot.getString("phoneNumber"));
            Timestamp requestedAtTs = snapshot.getTimestamp("requestedAt");
            Instant requestedAt = requestedAtTs == null ? null : requestedAtTs.toDate().toInstant();

            executor.submit(() -> processarComando(requestId, action, phoneNumber, requestedAt));
        });
    }

    private void aplicarSettings(DocumentSnapshot snapshot, boolean refreshAndPublish) {
        String newGroupId = nonNull(snapshot.getString("groupId"));
        String newGroupName = nonNull(snapshot.getString("groupName"));

        String previousGroupId = nonNull(wahaService.getGroupId());
        wahaService.setActiveGroupId(newGroupId);
        selectedGroupName = newGroupName;

        if (!refreshAndPublish) {
            return;
        }

        String effectiveGroupId = nonNull(wahaService.getGroupId());
        if (!Objects.equals(previousGroupId, effectiveGroupId)) {
            log.info("Grupo WhatsApp ativo atualizado via app para {}.", effectiveGroupId);
            if ("WORKING".equals(sessionState)) {
                recarregarMembrosDoGrupoAtual();
            } else {
                groupMembers = List.of();
            }
            lastSyncedGroupId = effectiveGroupId;
        }
        publicarEstadoInterno(true, true);
    }

    void sincronizarEstado(boolean forcePublish) {
        WahaService.SessionInfo info;
        try {
            info = wahaService.obterEstadoSessao();
        } catch (RuntimeException exception) {
            log.debug("WAHA ainda indisponível durante sincronização: {}", exception.getMessage());
            sessionState = "STARTING";
            publicarEstadoInterno(true, forcePublish);
            return;
        }

        long nowMillis = System.currentTimeMillis();
        if (("STOPPED".equals(info.status()) || "FAILED".equals(info.status()))
                && (nowMillis - lastAutoRecoveryMillis) >= AUTO_RECOVERY_COOLDOWN_MS) {
            lastAutoRecoveryMillis = nowMillis;
            try {
                wahaService.garantirSessaoIniciada();
                info = wahaService.obterEstadoSessao();
            } catch (RuntimeException exception) {
                log.warn("Não foi possível recuperar a sessão WAHA automaticamente.", exception);
            }
        }

        String previousState = sessionState;
        sessionState = info.status();
        connectedPhone = formatConnectedIdentity(info);

        if ("SCAN_QR_CODE".equals(sessionState)) {
            try {
                qrBase64 = nonNull(wahaService.obterQrCodeBase64());
            } catch (RuntimeException exception) {
                log.debug("QR Code ainda não disponível: {}", exception.getMessage());
            }
        } else if ("WORKING".equals(sessionState)) {
            qrBase64 = "";
            pairingCode = "";
            pairingPhone = "";
            pairingError = "";

            String activeGroupId = nonNull(wahaService.getGroupId());
            long now = System.currentTimeMillis();
            boolean enteredWorking = !"WORKING".equals(previousState);
            boolean groupChanged = !Objects.equals(lastSyncedGroupId, activeGroupId);
            boolean refreshDue = (now - lastGroupsRefreshMillis) >= GROUPS_REFRESH_INTERVAL_MS;

            if (enteredWorking) {
                // Publica imediatamente o estado WORKING antes de carregar grupos para a app refletir logo a ligação.
                publicarEstadoInterno(true, true);
            }

            if (enteredWorking || groupChanged || refreshDue) {
                recarregarGruposEMembros(now);
            }
        } else if ("STOPPED".equals(sessionState) || "FAILED".equals(sessionState)) {
            qrBase64 = "";
        }

        publicarEstadoInterno(true, forcePublish);
    }

    void processarComando(String requestId, String action, String phoneNumber, Instant requestedAt) {
        if (requestId == null || requestId.isBlank()) {
            return;
        }
        String trimmedId = requestId.trim();
        if (trimmedId.equals(lastHandledCommandId)) {
            return;
        }
        if (isCommandExpired(requestedAt, Instant.now())) {
            log.info("Comando {} ({}) ignorado por ter mais de {} segundos.", trimmedId, action, COMMAND_MAX_AGE_SECONDS);
            lastHandledCommandId = trimmedId;
            return;
        }

        lastHandledCommandId = trimmedId;
        lastCommandStatus = "RUNNING";
        lastCommandMessage = "A processar pedido…";
        publicarEstadoInterno(true, true);

        String normalizedAction = action == null ? "" : action.trim().toUpperCase(Locale.ROOT);
        try {
            switch (normalizedAction) {
                case "START_QR" -> executarStartQr();
                case "REQUEST_PAIRING_CODE" -> executarRequestPairingCode(phoneNumber);
                case "REFRESH_GROUPS" -> executarRefreshGroups();
                case "SEND_TEST_MESSAGE" -> executarSendTestMessage();
                case "LOGOUT_WHATSAPP" -> executarLogout();
                default -> {
                    lastCommandStatus = "ERROR";
                    lastCommandMessage = "Ação desconhecida.";
                }
            }
        } catch (IllegalArgumentException | IllegalStateException exception) {
            lastCommandStatus = "ERROR";
            String friendly = safeFriendlyMessage(exception.getMessage(), "Não foi possível concluir o pedido.");
            lastCommandMessage = friendly;
            if ("REQUEST_PAIRING_CODE".equals(normalizedAction)) {
                pairingError = friendly;
            }
        } catch (RuntimeException exception) {
            log.warn("Erro ao executar comando WhatsApp {}: {}", normalizedAction, exception.getMessage());
            lastCommandStatus = "ERROR";
            String friendly = "Não foi possível comunicar com o servidor WhatsApp. Tente novamente.";
            lastCommandMessage = friendly;
            if ("REQUEST_PAIRING_CODE".equals(normalizedAction)) {
                pairingError = friendly;
            }
        }

        publicarEstadoInterno(true, true);
    }

    private void executarStartQr() {
        wahaService.garantirSessaoIniciada();
        WahaService.SessionInfo info = aguardarEstadoParaLigacao();
        sessionState = info.status();
        connectedPhone = formatConnectedIdentity(info);

        if ("WORKING".equals(sessionState)) {
            qrBase64 = "";
            pairingCode = "";
            pairingError = "";
            lastCommandStatus = "OK";
            lastCommandMessage = "O WhatsApp já está ligado.";
            return;
        }

        qrBase64 = nonNull(wahaService.obterQrCodeBase64());
        pairingError = "";
        if (!qrBase64.isBlank()) {
            lastCommandStatus = "OK";
            lastCommandMessage = "QR Code atualizado!";
        } else {
            lastCommandStatus = "OK";
            lastCommandMessage = "A preparar QR Code… aguarde alguns segundos.";
        }
    }

    private void executarRequestPairingCode(String phoneNumber) {
        WahaService.SessionInfo current = wahaService.obterEstadoSessao();
        if ("WORKING".equals(current.status())) {
            String message = "O WhatsApp já está ligado. Desligue a conta primeiro para ligar outra.";
            pairingError = message;
            lastCommandStatus = "ERROR";
            lastCommandMessage = message;
            return;
        }

        String normalizedPhone = WahaService.normalizarTelefoneParaEmparelhamento(phoneNumber);
        wahaService.garantirSessaoIniciada();
        WahaService.SessionInfo ready = aguardarEstadoParaLigacao();
        sessionState = ready.status();
        if ("WORKING".equals(ready.status())) {
            String message = "O WhatsApp já está ligado. Desligue a conta primeiro para ligar outra.";
            pairingError = message;
            lastCommandStatus = "ERROR";
            lastCommandMessage = message;
            return;
        }

        String code = wahaService.pedirCodigoEmparelhamento(normalizedPhone);
        pairingCode = code;
        pairingPhone = normalizedPhone;
        pairingError = "";
        lastCommandStatus = "OK";
        lastCommandMessage = "Código gerado! Introduza-o no WhatsApp em Dispositivos associados.";
    }

    private void executarRefreshGroups() {
        WahaService.SessionInfo current = wahaService.obterEstadoSessao();
        sessionState = current.status();
        if (!"WORKING".equals(current.status())) {
            throw new IllegalStateException("Ligue o WhatsApp primeiro antes de atualizar os grupos.");
        }
        recarregarGruposEMembros(System.currentTimeMillis());
        lastCommandStatus = "OK";
        lastCommandMessage = "Lista de grupos atualizada.";
    }

    private void executarSendTestMessage() {
        WahaService.SessionInfo current = wahaService.obterEstadoSessao();
        sessionState = current.status();
        if (!"WORKING".equals(current.status())) {
            throw new IllegalStateException("O WhatsApp não está ligado neste momento.");
        }
        String activeGroupId = nonNull(wahaService.getGroupId());
        if (activeGroupId.isBlank()) {
            throw new IllegalStateException("Selecione primeiro o grupo de voluntários.");
        }
        wahaService.enviarMensagemDeTeste();
        lastCommandStatus = "OK";
        lastCommandMessage = "Mensagem de teste enviada para o grupo!";
    }

    private void executarLogout() {
        wahaService.terminarSessao();
        connectedPhone = "";
        groups = List.of();
        groupMembers = List.of();
        pairingCode = "";
        pairingPhone = "";
        pairingError = "";
        lastSyncedGroupId = "";
        lastGroupsRefreshMillis = 0L;

        WahaService.SessionInfo after = aguardarEstadoParaLigacao();
        sessionState = after.status();
        if ("SCAN_QR_CODE".equals(sessionState)) {
            try {
                qrBase64 = nonNull(wahaService.obterQrCodeBase64());
            } catch (RuntimeException ignored) {
                qrBase64 = "";
            }
        } else {
            qrBase64 = "";
        }

        lastCommandStatus = "OK";
        lastCommandMessage = "Conta desligada. Pode ligar um novo WhatsApp agora.";
    }

    private WahaService.SessionInfo aguardarEstadoParaLigacao() {
        long deadline = System.currentTimeMillis() + waitForQrTimeoutMs;
        WahaService.SessionInfo latest = wahaService.obterEstadoSessao();
        while (!"SCAN_QR_CODE".equals(latest.status())
                && !"WORKING".equals(latest.status())
                && System.currentTimeMillis() < deadline) {
            if (waitPollIntervalMs > 0) {
                try {
                    Thread.sleep(waitPollIntervalMs);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            latest = wahaService.obterEstadoSessao();
        }
        return latest;
    }

    private void recarregarGruposEMembros(long now) {
        try {
            groups = wahaService.listarGrupos();
            String activeGroupId = nonNull(wahaService.getGroupId());
            if (!activeGroupId.isBlank() && selectedGroupName.isBlank()) {
                for (WahaService.WhatsAppGroup group : groups) {
                    if (activeGroupId.equals(group.id())) {
                        selectedGroupName = group.name();
                        break;
                    }
                }
            }
            recarregarMembrosDoGrupoAtual();
            lastSyncedGroupId = activeGroupId;
            lastGroupsRefreshMillis = now;
        } catch (RuntimeException exception) {
            log.warn("Falha ao sincronizar grupos/participantes do WhatsApp: {}", exception.getMessage());
        }
    }

    private void recarregarMembrosDoGrupoAtual() {
        String activeGroupId = nonNull(wahaService.getGroupId());
        if (activeGroupId.isBlank()) {
            groupMembers = List.of();
            return;
        }
        try {
            groupMembers = wahaService.listarParticipantesDetalhados(activeGroupId);
        } catch (RuntimeException exception) {
            log.warn("Falha ao listar membros do grupo {}: {}", activeGroupId, exception.getMessage());
        }
    }

    private void publicarEstadoInterno(boolean botOnline, boolean force) {
        String activeGroupId = nonNull(wahaService.getGroupId());
        List<Map<String, Object>> serializedGroups = new ArrayList<>(groups.size());
        for (WahaService.WhatsAppGroup group : groups) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", group.id());
            item.put("name", group.name());
            serializedGroups.add(item);
        }

        List<Map<String, Object>> serializedMembers = new ArrayList<>(groupMembers.size());
        for (WahaService.GroupMember member : groupMembers) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("whatsappId", member.whatsappId());
            item.put("displayName", member.displayName());
            item.put("phone", member.phone());
            serializedMembers.add(item);
        }

        Map<String, Object> payload = new HashMap<>();
        payload.put("botOnline", botOnline);
        payload.put("sessionState", nonNull(sessionState));
        payload.put("connectedPhone", nonNull(connectedPhone));
        payload.put("qrBase64", nonNull(qrBase64));
        payload.put("pairingCode", nonNull(pairingCode));
        payload.put("pairingPhone", nonNull(pairingPhone));
        payload.put("pairingError", nonNull(pairingError));
        payload.put("selectedGroupId", activeGroupId);
        payload.put("selectedGroupName", nonNull(selectedGroupName));
        payload.put("groups", serializedGroups);
        payload.put("groupMembers", serializedMembers);
        payload.put("lastCommandId", nonNull(lastHandledCommandId));
        payload.put("lastCommandStatus", nonNull(lastCommandStatus));
        payload.put("lastCommandMessage", nonNull(lastCommandMessage));

        String signature = payload.toString();
        long now = System.currentTimeMillis();
        if (!force && signature.equals(lastPublishedSignature) && (now - lastPublishMillis) < heartbeatIntervalMs) {
            return;
        }

        payload.put("lastHeartbeat", FieldValue.serverTimestamp());
        payload.put("updatedAt", FieldValue.serverTimestamp());

        try {
            docRef(DOC_STATUS).set(payload).get();
            lastPublishedSignature = signature;
            lastPublishMillis = now;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            log.warn("Publicação de estado em whatsapp_config/status interrompida.", exception);
        } catch (ExecutionException exception) {
            log.warn("Não foi possível publicar estado em whatsapp_config/status.", exception.getCause());
        }
    }

    private DocumentReference docRef(String docId) {
        return firestore.collection(configCollection).document(docId);
    }

    static boolean isCommandExpired(Instant requestedAt, Instant now) {
        if (requestedAt == null) {
            return false;
        }
        return Duration.between(requestedAt, now).getSeconds() > COMMAND_MAX_AGE_SECONDS;
    }

    private static String formatConnectedIdentity(WahaService.SessionInfo info) {
        if (info == null) {
            return "";
        }
        String phone = "";
        String meId = nonNull(info.meId());
        if (meId.endsWith("@c.us") || meId.endsWith("@s.whatsapp.net")) {
            phone = meId.substring(0, meId.indexOf('@')).replaceAll("[^0-9]", "");
        }
        String pushName = nonNull(info.mePushName());
        if (!pushName.isBlank() && !phone.isBlank()) {
            return pushName + " (+" + phone + ")";
        }
        if (!phone.isBlank()) {
            return "+" + phone;
        }
        return pushName;
    }

    private static String safeFriendlyMessage(String message, String fallback) {
        if (message == null || message.isBlank()) {
            return fallback;
        }
        String trimmed = message.trim();
        if (trimmed.contains("http://") || trimmed.contains("https://")) {
            return fallback;
        }
        return trimmed.length() <= 220 ? trimmed : trimmed.substring(0, 220);
    }

    private static String nonNull(String value) {
        return value == null ? "" : value.trim();
    }

    String getLastHandledCommandId() {
        return lastHandledCommandId;
    }

    String getLastCommandStatus() {
        return lastCommandStatus;
    }

    String getPairingCode() {
        return pairingCode;
    }

    String getPairingError() {
        return pairingError;
    }
}

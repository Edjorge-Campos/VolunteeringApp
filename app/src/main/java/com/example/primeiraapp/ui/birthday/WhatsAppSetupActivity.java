package com.example.primeiraapp.ui.birthday;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.example.primeiraapp.R;
import com.example.primeiraapp.domain.WhatsAppPairingValidator;
import com.example.primeiraapp.model.AuthenticatedUser;
import com.example.primeiraapp.model.WhatsAppBotStatus;
import com.example.primeiraapp.model.WhatsAppExecutionLog;
import com.example.primeiraapp.model.WhatsAppGroup;
import com.example.primeiraapp.model.enums.WhatsAppSessionState;
import com.example.primeiraapp.repository.ResultCallback;
import com.example.primeiraapp.repository.WhatsAppConfigRepository;
import com.example.primeiraapp.repository.firebase.FirebaseWhatsAppConfigRepository;
import com.example.primeiraapp.repository.firebase.FirestoreErrorMapper;
import com.example.primeiraapp.ui.base.BaseActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.card.MaterialCardView;

import java.util.List;

/**
 * Ecrã guiado para administradores pouco técnicos ligarem a conta WhatsApp
 * (por código de emparelhamento de 8 dígitos ou QR Code), escolherem o grupo
 * de voluntários e testarem o envio automático sem tocar em terminal nem ficheiros.
 */
public class WhatsAppSetupActivity extends BaseActivity {

    private static final long HEARTBEAT_TICK_MS = 15_000L;

    private final WhatsAppConfigRepository configRepository = new FirebaseWhatsAppConfigRepository();
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final Runnable heartbeatTickRunnable = new Runnable() {
        @Override
        public void run() {
            renderStatus();
            uiHandler.postDelayed(this, HEARTBEAT_TICK_MS);
        }
    };

    private TextView badgeSetupStatus;
    private TextView txtSetupStatusDetail;
    private TextView txtCommandFeedback;
    private MaterialButton btnLogoutWhatsapp;

    private MaterialCardView cardStepLinkAccount;
    private MaterialButtonToggleGroup toggleLinkMethod;
    private MaterialButton btnTabPairingCode;
    private MaterialButton btnTabQrCode;

    private LinearLayout containerPairingCode;
    private EditText inputPairingPhone;
    private MaterialButton btnRequestPairingCode;
    private LinearLayout pairingCodeBox;
    private TextView txtPairingCode;
    private MaterialButton btnCopyPairingCode;
    private TextView txtPairingError;

    private LinearLayout containerQrCode;
    private ImageView imgQrCode;
    private TextView txtQrPlaceholder;
    private MaterialButton btnRefreshQr;

    private MaterialCardView cardStepGroup;
    private TextView txtSelectedGroupName;
    private MaterialButton btnPickGroup;
    private MaterialButton btnRefreshGroups;

    private MaterialCardView cardStepTest;
    private TextView txtLastExecutionLog;
    private MaterialButton btnSendTestMessage;

    private WhatsAppConfigRepository.ListenerHandle statusListener;
    private WhatsAppBotStatus latestStatus = WhatsAppBotStatus.offline();
    private WhatsAppExecutionLog latestLog;
    private String pendingCommandId = "";
    private String lastRenderedQrBase64 = "";
    private boolean autoQrRequested = false;

    @Override
    protected boolean requiresAdminAuthorization() {
        return true;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_whatsapp_setup);
        bindBackButton(R.id.btnBackWhatsappSetup);

        badgeSetupStatus = findViewById(R.id.badgeSetupStatus);
        txtSetupStatusDetail = findViewById(R.id.txtSetupStatusDetail);
        txtCommandFeedback = findViewById(R.id.txtCommandFeedback);
        btnLogoutWhatsapp = findViewById(R.id.btnLogoutWhatsapp);

        cardStepLinkAccount = findViewById(R.id.cardStepLinkAccount);
        toggleLinkMethod = findViewById(R.id.toggleLinkMethod);
        btnTabPairingCode = findViewById(R.id.btnTabPairingCode);
        btnTabQrCode = findViewById(R.id.btnTabQrCode);

        containerPairingCode = findViewById(R.id.containerPairingCode);
        inputPairingPhone = findViewById(R.id.inputPairingPhone);
        btnRequestPairingCode = findViewById(R.id.btnRequestPairingCode);
        pairingCodeBox = findViewById(R.id.pairingCodeBox);
        txtPairingCode = findViewById(R.id.txtPairingCode);
        btnCopyPairingCode = findViewById(R.id.btnCopyPairingCode);
        txtPairingError = findViewById(R.id.txtPairingError);

        containerQrCode = findViewById(R.id.containerQrCode);
        imgQrCode = findViewById(R.id.imgQrCode);
        txtQrPlaceholder = findViewById(R.id.txtQrPlaceholder);
        btnRefreshQr = findViewById(R.id.btnRefreshQr);

        cardStepGroup = findViewById(R.id.cardStepGroup);
        txtSelectedGroupName = findViewById(R.id.txtSelectedGroupName);
        btnPickGroup = findViewById(R.id.btnPickGroup);
        btnRefreshGroups = findViewById(R.id.btnRefreshGroups);

        cardStepTest = findViewById(R.id.cardStepTest);
        txtLastExecutionLog = findViewById(R.id.txtLastExecutionLog);
        btnSendTestMessage = findViewById(R.id.btnSendTestMessage);

        toggleLinkMethod.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) {
                return;
            }
            renderLinkingMode();
            if (checkedId == R.id.btnTabQrCode) {
                maybeAutoStartQr();
            }
        });

        btnRequestPairingCode.setOnClickListener(v -> requestPairingCode());
        btnCopyPairingCode.setOnClickListener(v -> copyPairingCode());
        btnRefreshQr.setOnClickListener(v -> sendBotCommand(
                WhatsAppConfigRepository.ACTION_START_QR,
                "",
                "A pedir novo QR Code…"
        ));
        btnPickGroup.setOnClickListener(v -> openGroupPicker());
        btnRefreshGroups.setOnClickListener(v -> sendBotCommand(
                WhatsAppConfigRepository.ACTION_REFRESH_GROUPS,
                "",
                "A atualizar lista de grupos…"
        ));
        btnSendTestMessage.setOnClickListener(v -> sendBotCommand(
                WhatsAppConfigRepository.ACTION_SEND_TEST_MESSAGE,
                "",
                "A enviar mensagem de teste…"
        ));
        btnLogoutWhatsapp.setOnClickListener(v -> confirmLogout());

        renderLinkingMode();
    }

    @Override
    protected void onStart() {
        super.onStart();
        statusListener = configRepository.observeStatus(new ResultCallback<WhatsAppBotStatus>() {
            @Override
            public void onSuccess(WhatsAppBotStatus status) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                latestStatus = status != null ? status : WhatsAppBotStatus.offline();
                reconcilePendingCommand();
                renderStatus();
            }

            @Override
            public void onError(Exception error) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showFeedback(
                        FirestoreErrorMapper.toUserMessage(error, "Não foi possível ler o estado do WhatsApp."),
                        true
                );
            }
        });
        loadLatestLog();
        uiHandler.postDelayed(heartbeatTickRunnable, HEARTBEAT_TICK_MS);
    }

    @Override
    protected void onStop() {
        super.onStop();
        uiHandler.removeCallbacks(heartbeatTickRunnable);
        if (statusListener != null) {
            statusListener.remove();
            statusListener = null;
        }
    }

    private void loadLatestLog() {
        configRepository.getLatestExecutionLog(new ResultCallback<WhatsAppExecutionLog>() {
            @Override
            public void onSuccess(WhatsAppExecutionLog log) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                latestLog = log;
                renderExecutionLog();
            }

            @Override
            public void onError(Exception error) {
                // Silencioso: ausência de logs não bloqueia a configuração.
            }
        });
    }

    private void reconcilePendingCommand() {
        if (pendingCommandId.isEmpty()) {
            return;
        }
        if (!pendingCommandId.equals(latestStatus.getLastCommandId())) {
            return;
        }
        String cmdStatus = latestStatus.getLastCommandStatus();
        if ("OK".equalsIgnoreCase(cmdStatus)) {
            pendingCommandId = "";
            String msg = latestStatus.getLastCommandMessage().isEmpty()
                    ? "Pedido concluído com sucesso!"
                    : latestStatus.getLastCommandMessage();
            showFeedback(msg, false);
            loadLatestLog();
        } else if ("ERROR".equalsIgnoreCase(cmdStatus)) {
            pendingCommandId = "";
            String msg = latestStatus.getLastCommandMessage().isEmpty()
                    ? "Não foi possível concluir o pedido."
                    : latestStatus.getLastCommandMessage();
            showFeedback(msg, true);
        } else if ("RUNNING".equalsIgnoreCase(cmdStatus)) {
            String msg = latestStatus.getLastCommandMessage().isEmpty()
                    ? "A processar pedido…"
                    : latestStatus.getLastCommandMessage();
            showFeedback(msg, false);
        }
    }

    private void renderStatus() {
        long now = System.currentTimeMillis();
        boolean serverReachable = latestStatus.isServerReachable(now);
        WhatsAppSessionState effectiveState = latestStatus.getEffectiveState(now);
        boolean connected = effectiveState.isConnected();
        boolean busy = !pendingCommandId.isEmpty();

        badgeSetupStatus.setText(effectiveState.getBadgeLabel());
        if (connected) {
            badgeSetupStatus.setBackgroundResource(R.drawable.bg_badge_subscribed);
            badgeSetupStatus.setTextColor(getColorCompat(R.color.status_subscribed_text));
            String identity = latestStatus.getConnectedPhone();
            txtSetupStatusDetail.setText(
                    identity.isEmpty()
                            ? "WhatsApp ligado e pronto para enviar parabéns automaticamente."
                            : "Ligado como " + identity + "."
            );
            autoQrRequested = false;
        } else if (effectiveState == WhatsAppSessionState.OFFLINE) {
            badgeSetupStatus.setBackgroundResource(R.drawable.bg_badge_closed);
            badgeSetupStatus.setTextColor(getColorCompat(R.color.on_error_container));
            txtSetupStatusDetail.setText(getString(R.string.whatsapp_setup_server_offline_help));
        } else if (effectiveState == WhatsAppSessionState.SCAN_QR_CODE) {
            badgeSetupStatus.setBackgroundResource(R.drawable.bg_badge_warning);
            badgeSetupStatus.setTextColor(getColorCompat(R.color.status_warning_text));
            txtSetupStatusDetail.setText("Pronto para associar. Escolha código por telemóvel ou QR Code abaixo.");
        } else {
            badgeSetupStatus.setBackgroundResource(R.drawable.bg_badge_neutral);
            badgeSetupStatus.setTextColor(getColorCompat(R.color.text_secondary));
            txtSetupStatusDetail.setText("A aguardar que o WhatsApp fique pronto…");
        }

        btnLogoutWhatsapp.setVisibility(connected ? View.VISIBLE : View.GONE);
        btnLogoutWhatsapp.setEnabled(serverReachable && !busy);

        cardStepLinkAccount.setVisibility(serverReachable && !connected ? View.VISIBLE : View.GONE);
        btnRequestPairingCode.setEnabled(serverReachable && !busy);
        btnRefreshQr.setEnabled(serverReachable && !busy);

        renderPairingState();
        renderQrCode();
        renderGroupAndTestCards(serverReachable, connected, busy);
        renderExecutionLog();
    }

    private void renderLinkingMode() {
        boolean isCodeTab = toggleLinkMethod.getCheckedButtonId() == R.id.btnTabPairingCode;
        containerPairingCode.setVisibility(isCodeTab ? View.VISIBLE : View.GONE);
        containerQrCode.setVisibility(isCodeTab ? View.GONE : View.VISIBLE);

        styleTabButton(btnTabPairingCode, isCodeTab);
        styleTabButton(btnTabQrCode, !isCodeTab);
    }

    private void styleTabButton(MaterialButton button, boolean selected) {
        if (selected) {
            button.setBackgroundTintList(ColorStateList.valueOf(getColorCompat(R.color.primary_container)));
            button.setStrokeColor(ColorStateList.valueOf(getColorCompat(R.color.primary)));
            button.setTextColor(getColorCompat(R.color.on_primary_container));
        } else {
            button.setBackgroundTintList(ColorStateList.valueOf(getColorCompat(R.color.surface_subtle)));
            button.setStrokeColor(ColorStateList.valueOf(getColorCompat(R.color.input_stroke)));
            button.setTextColor(getColorCompat(R.color.text_secondary));
        }
    }

    private void renderPairingState() {
        if (latestStatus.hasPairingCode()) {
            pairingCodeBox.setVisibility(View.VISIBLE);
            txtPairingCode.setText(latestStatus.getPairingCode());
        } else {
            pairingCodeBox.setVisibility(View.GONE);
        }

        if (!latestStatus.getPairingError().isEmpty()) {
            txtPairingError.setVisibility(View.VISIBLE);
            txtPairingError.setText(latestStatus.getPairingError());
        } else {
            txtPairingError.setVisibility(View.GONE);
        }
    }

    private void renderQrCode() {
        String qrBase64 = latestStatus.getQrBase64();
        if (qrBase64.isEmpty()) {
            lastRenderedQrBase64 = "";
            imgQrCode.setVisibility(View.GONE);
            txtQrPlaceholder.setVisibility(View.VISIBLE);
            return;
        }
        if (qrBase64.equals(lastRenderedQrBase64)) {
            return;
        }
        try {
            byte[] decoded = Base64.decode(qrBase64, Base64.DEFAULT);
            Bitmap bitmap = BitmapFactory.decodeByteArray(decoded, 0, decoded.length);
            if (bitmap != null) {
                lastRenderedQrBase64 = qrBase64;
                imgQrCode.setImageBitmap(bitmap);
                imgQrCode.setVisibility(View.VISIBLE);
                txtQrPlaceholder.setVisibility(View.GONE);
                return;
            }
        } catch (IllegalArgumentException ignored) {
            // Base64 inválido: mantém mensagem de espera.
        }
        imgQrCode.setVisibility(View.GONE);
        txtQrPlaceholder.setVisibility(View.VISIBLE);
    }

    private void renderGroupAndTestCards(boolean serverReachable, boolean connected, boolean busy) {
        cardStepGroup.setAlpha(connected ? 1f : 0.55f);
        if (latestStatus.hasSelectedGroup()) {
            txtSelectedGroupName.setText("Grupo selecionado: " + latestStatus.getDisplayGroupName());
        } else {
            txtSelectedGroupName.setText(getString(R.string.whatsapp_setup_no_group));
        }

        btnPickGroup.setEnabled(serverReachable && connected && !busy);
        btnRefreshGroups.setEnabled(serverReachable && connected && !busy);

        boolean canTest = serverReachable && connected && latestStatus.hasSelectedGroup() && !busy;
        cardStepTest.setAlpha((connected && latestStatus.hasSelectedGroup()) ? 1f : 0.55f);
        btnSendTestMessage.setEnabled(canTest);
    }

    private void renderExecutionLog() {
        if (latestLog == null) {
            txtLastExecutionLog.setText("Último envio automático: ainda sem registo.");
            return;
        }
        txtLastExecutionLog.setText("Último envio automático: " + latestLog.getFriendlySummary());
    }

    private void maybeAutoStartQr() {
        long now = System.currentTimeMillis();
        if (autoQrRequested
                || !latestStatus.isServerReachable(now)
                || latestStatus.getEffectiveState(now).isConnected()
                || latestStatus.hasQrCode()
                || !pendingCommandId.isEmpty()) {
            return;
        }
        autoQrRequested = true;
        sendBotCommand(WhatsAppConfigRepository.ACTION_START_QR, "", "A preparar QR Code…");
    }

    private void requestPairingCode() {
        String normalizedPhone;
        try {
            normalizedPhone = WhatsAppPairingValidator.normalizePhoneForPairing(
                    inputPairingPhone.getText() == null ? "" : inputPairingPhone.getText().toString()
            );
        } catch (IllegalArgumentException validationError) {
            txtPairingError.setVisibility(View.VISIBLE);
            txtPairingError.setText(validationError.getMessage());
            showLongToast(validationError.getMessage());
            return;
        }

        txtPairingError.setVisibility(View.GONE);
        sendBotCommand(
                WhatsAppConfigRepository.ACTION_REQUEST_PAIRING_CODE,
                normalizedPhone,
                "A gerar código de emparelhamento…"
        );
    }

    private void copyPairingCode() {
        String code = latestStatus.getPairingCode();
        if (code.isEmpty()) {
            return;
        }
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("Código WhatsApp", code));
            showShortToast("Código copiado! Cole no WhatsApp em Dispositivos associados.");
        }
    }

    private void openGroupPicker() {
        List<WhatsAppGroup> groups = latestStatus.getGroups();
        if (groups.isEmpty()) {
            showLongToast("Ainda não há grupos carregados. Toque em 'Atualizar lista'.");
            return;
        }

        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null) {
            navigateToLoginClearingTask();
            return;
        }

        CharSequence[] labels = new CharSequence[groups.size()];
        for (int i = 0; i < groups.size(); i++) {
            labels[i] = groups.get(i).getDisplayName();
        }

        new AlertDialog.Builder(this)
                .setTitle("Escolher grupo de voluntários")
                .setItems(labels, (dialog, which) -> saveGroup(groups.get(which), currentUser.getUid()))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void saveGroup(WhatsAppGroup group, String uid) {
        btnPickGroup.setEnabled(false);
        configRepository.saveSelectedGroup(group, uid, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showFeedback("Grupo '" + group.getDisplayName() + "' guardado com sucesso!", false);
                showShortToast("Grupo selecionado!");
                renderStatus();
            }

            @Override
            public void onError(Exception error) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showFeedback(
                        FirestoreErrorMapper.toUserMessage(error, "Não foi possível guardar o grupo."),
                        true
                );
                renderStatus();
            }
        });
    }

    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle("Desligar conta WhatsApp")
                .setMessage("Tem a certeza que pretende desligar a conta atual? Depois pode ligar outra conta na mesma app.")
                .setPositiveButton("Desligar", (dialog, which) -> sendBotCommand(
                        WhatsAppConfigRepository.ACTION_LOGOUT_WHATSAPP,
                        "",
                        "A desligar conta WhatsApp…"
                ))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void sendBotCommand(String action, String phoneNumber, String progressMessage) {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null) {
            navigateToLoginClearingTask();
            return;
        }
        if (!latestStatus.isServerReachable(System.currentTimeMillis())) {
            showLongToast(getString(R.string.whatsapp_setup_server_offline_help));
            return;
        }

        showFeedback(progressMessage, false);
        btnRequestPairingCode.setEnabled(false);
        btnRefreshQr.setEnabled(false);
        btnRefreshGroups.setEnabled(false);
        btnSendTestMessage.setEnabled(false);
        btnLogoutWhatsapp.setEnabled(false);

        configRepository.sendCommand(action, phoneNumber, currentUser.getUid(), new ResultCallback<String>() {
            @Override
            public void onSuccess(String requestId) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                pendingCommandId = requestId;
                renderStatus();
            }

            @Override
            public void onError(Exception error) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                pendingCommandId = "";
                showFeedback(
                        FirestoreErrorMapper.toUserMessage(error, "Não foi possível enviar o pedido."),
                        true
                );
                renderStatus();
            }
        });
    }

    private void showFeedback(String message, boolean isError) {
        txtCommandFeedback.setVisibility(View.VISIBLE);
        txtCommandFeedback.setText(message);
        if (isError) {
            txtCommandFeedback.setBackgroundResource(R.drawable.bg_status_banner_error);
            txtCommandFeedback.setTextColor(getColorCompat(R.color.on_error_container));
        } else {
            txtCommandFeedback.setBackgroundResource(R.drawable.bg_badge_available);
            txtCommandFeedback.setTextColor(getColorCompat(R.color.status_available_text));
        }
    }
}

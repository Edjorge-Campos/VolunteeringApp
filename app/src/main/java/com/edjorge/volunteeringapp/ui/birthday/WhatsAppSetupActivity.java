package com.edjorge.volunteeringapp.ui.birthday;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.domain.WhatsAppPairingValidator;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.WhatsAppBotStatus;
import com.edjorge.volunteeringapp.model.WhatsAppExecutionLog;
import com.edjorge.volunteeringapp.model.WhatsAppGroup;
import com.edjorge.volunteeringapp.model.enums.WhatsAppSessionState;
import com.edjorge.volunteeringapp.repository.WhatsAppConfigRepository;
import com.edjorge.volunteeringapp.ui.base.BaseActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.card.MaterialCardView;

import java.util.List;

public class WhatsAppSetupActivity extends BaseActivity {

    private static final long HEARTBEAT_TICK_MS = 15_000L;

    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final QrBitmapCache qrBitmapCache = new QrBitmapCache();
    private final Runnable heartbeatTickRunnable = new Runnable() {
        @Override
        public void run() {
            renderStatus();
            uiHandler.postDelayed(this, HEARTBEAT_TICK_MS);
        }
    };

    private WhatsAppSetupViewModel viewModel;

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

    @Override
    protected boolean requiresAdminAuthorization() {
        return true;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_whatsapp_setup);
        bindBackButton(R.id.btnBackWhatsappSetup);

        viewModel = new ViewModelProvider(this).get(WhatsAppSetupViewModel.class);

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
        MaterialButton btnCopyPairingCode = findViewById(R.id.btnCopyPairingCode);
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
                AuthenticatedUser user = getCurrentAuthenticatedUser();
                if (user != null) {
                    viewModel.maybeAutoStartQr(user.getUid());
                }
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

        viewModel.getBotStatus().observe(this, status -> renderStatus());
        viewModel.getPendingCommandId().observe(this, pending -> renderStatus());
        viewModel.getLatestLog().observe(this, this::renderExecutionLog);
        viewModel.getFeedback().observe(this, this::renderFeedback);
        viewModel.getToastMessage().observe(this, msg -> {
            if (msg != null) {
                showShortToast(msg);
                viewModel.consumeToastMessage();
            }
        });

        renderLinkingMode();
    }

    @Override
    protected void onStart() {
        super.onStart();
        viewModel.startObserving();
        uiHandler.postDelayed(heartbeatTickRunnable, HEARTBEAT_TICK_MS);
    }

    @Override
    protected void onStop() {
        super.onStop();
        uiHandler.removeCallbacks(heartbeatTickRunnable);
        if (!isChangingConfigurations()) {
            viewModel.stopObserving();
        }
    }

    private void renderStatus() {
        WhatsAppBotStatus status = viewModel.currentStatus();
        long now = System.currentTimeMillis();
        boolean serverReachable = status.isServerReachable(now);
        WhatsAppSessionState effectiveState = status.getEffectiveState(now);
        boolean connected = effectiveState.isConnected();
        boolean busy = viewModel.isBusy();

        badgeSetupStatus.setText(effectiveState.getBadgeLabel());
        if (connected) {
            badgeSetupStatus.setBackgroundResource(R.drawable.bg_badge_subscribed);
            badgeSetupStatus.setTextColor(getColorCompat(R.color.status_subscribed_text));
            String identity = status.getConnectedPhone();
            txtSetupStatusDetail.setText(identity.isEmpty()
                    ? "WhatsApp ligado e pronto para enviar parabéns automaticamente."
                    : "Ligado como " + identity + ".");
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

        renderPairingState(status);
        renderQrCode(status.getQrBase64());
        renderGroupAndTestCards(status, serverReachable, connected, busy);
    }

    private void renderLinkingMode() {
        boolean isCodeTab = toggleLinkMethod.getCheckedButtonId() == R.id.btnTabPairingCode;
        containerPairingCode.setVisibility(isCodeTab ? View.VISIBLE : View.GONE);
        containerQrCode.setVisibility(isCodeTab ? View.GONE : View.VISIBLE);

        styleTabButton(btnTabPairingCode, isCodeTab);
        styleTabButton(btnTabQrCode, !isCodeTab);
    }

    private void styleTabButton(MaterialButton button, boolean selected) {
        int bg = selected ? R.color.primary_container : R.color.surface_subtle;
        int stroke = selected ? R.color.primary : R.color.input_stroke;
        int text = selected ? R.color.on_primary_container : R.color.text_secondary;
        button.setBackgroundTintList(ColorStateList.valueOf(getColorCompat(bg)));
        button.setStrokeColor(ColorStateList.valueOf(getColorCompat(stroke)));
        button.setTextColor(getColorCompat(text));
    }

    private void renderPairingState(WhatsAppBotStatus status) {
        if (status.hasPairingCode()) {
            pairingCodeBox.setVisibility(View.VISIBLE);
            txtPairingCode.setText(status.getPairingCode());
        } else {
            pairingCodeBox.setVisibility(View.GONE);
        }

        if (!status.getPairingError().isEmpty()) {
            txtPairingError.setVisibility(View.VISIBLE);
            txtPairingError.setText(status.getPairingError());
        } else {
            txtPairingError.setVisibility(View.GONE);
        }
    }

    private void renderQrCode(String qrBase64) {
        Bitmap bitmap = qrBitmapCache.decode(qrBase64);
        if (bitmap != null) {
            imgQrCode.setImageBitmap(bitmap);
            imgQrCode.setVisibility(View.VISIBLE);
            txtQrPlaceholder.setVisibility(View.GONE);
        } else {
            imgQrCode.setVisibility(View.GONE);
            txtQrPlaceholder.setVisibility(View.VISIBLE);
        }
    }

    private void renderGroupAndTestCards(
            WhatsAppBotStatus status,
            boolean serverReachable,
            boolean connected,
            boolean busy
    ) {
        cardStepGroup.setAlpha(connected ? 1f : 0.55f);
        txtSelectedGroupName.setText(status.hasSelectedGroup()
                ? "Grupo selecionado: " + status.getDisplayGroupName()
                : getString(R.string.whatsapp_setup_no_group));

        btnPickGroup.setEnabled(serverReachable && connected && !busy);
        btnRefreshGroups.setEnabled(serverReachable && connected && !busy);

        boolean canTest = serverReachable && connected && status.hasSelectedGroup() && !busy;
        cardStepTest.setAlpha((connected && status.hasSelectedGroup()) ? 1f : 0.55f);
        btnSendTestMessage.setEnabled(canTest);
    }

    private void renderExecutionLog(@Nullable WhatsAppExecutionLog log) {
        txtLastExecutionLog.setText(log == null
                ? "Último envio automático: ainda sem registo."
                : "Último envio automático: " + log.getFriendlySummary());
    }

    private void renderFeedback(@Nullable WhatsAppSetupViewModel.FeedbackBanner banner) {
        if (banner == null) {
            txtCommandFeedback.setVisibility(View.GONE);
            return;
        }
        txtCommandFeedback.setVisibility(View.VISIBLE);
        txtCommandFeedback.setText(banner.getMessage());
        if (banner.isError()) {
            txtCommandFeedback.setBackgroundResource(R.drawable.bg_status_banner_error);
            txtCommandFeedback.setTextColor(getColorCompat(R.color.on_error_container));
        } else {
            txtCommandFeedback.setBackgroundResource(R.drawable.bg_badge_available);
            txtCommandFeedback.setTextColor(getColorCompat(R.color.status_available_text));
        }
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
        String code = viewModel.currentStatus().getPairingCode();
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
        List<WhatsAppGroup> groups = viewModel.currentStatus().getGroups();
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
                .setItems(labels, (dialog, which) ->
                        viewModel.saveSelectedGroup(groups.get(which), currentUser.getUid())
                )
                .setNegativeButton("Cancelar", null)
                .show();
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
        if (!viewModel.currentStatus().isServerReachable(System.currentTimeMillis())) {
            showLongToast(getString(R.string.whatsapp_setup_server_offline_help));
            return;
        }
        viewModel.sendCommand(action, phoneNumber, progressMessage, currentUser.getUid());
    }
}

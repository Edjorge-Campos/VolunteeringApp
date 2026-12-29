package com.edjorge.volunteeringapp.ui.testlab;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.domain.TesterNotificationComposer;
import com.edjorge.volunteeringapp.domain.TesterNotificationComposer.Preset;
import com.edjorge.volunteeringapp.domain.TesterNotificationComposer.ValidatedNotification;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.TestDataSummary;
import com.edjorge.volunteeringapp.model.UserProfile;
import com.edjorge.volunteeringapp.model.WhatsAppBotStatus;
import com.edjorge.volunteeringapp.notifications.AdminLowAttendanceReceiver;
import com.edjorge.volunteeringapp.notifications.ShiftReminderPreferences;
import com.edjorge.volunteeringapp.notifications.ShiftReminderScheduler;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.TestDataRepository;
import com.edjorge.volunteeringapp.repository.UserRepository;
import com.edjorge.volunteeringapp.repository.WhatsAppConfigRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseTestDataRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseUserRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseWhatsAppConfigRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirestoreErrorMapper;
import com.edjorge.volunteeringapp.ui.base.BaseActivity;
import com.edjorge.volunteeringapp.ui.birthday.WhatsAppSetupActivity;
import com.google.firebase.FirebaseApp;

import java.util.Collections;
import java.util.Map;

public final class TestLabActivity extends BaseActivity {

    private final TestDataRepository testDataRepository = new FirebaseTestDataRepository();
    private final UserRepository userRepository = new FirebaseUserRepository();
    private final WhatsAppConfigRepository whatsAppConfigRepository = new FirebaseWhatsAppConfigRepository();

    private TextView projectText;
    private TextView diagnosticsText;
    private TextView actionStatusText;
    private TextView whatsappBotStateText;
    private TextView statusText;
    private TextView countsText;
    private TextView sampleUsersText;
    private TextView shiftCountsText;

    private Spinner presetSpinner;
    private EditText titleInput;
    private EditText bodyInput;
    private CheckBox sendPhoneCheck;
    private CheckBox sendWhatsAppCheck;
    private View whatsappPhoneLayout;
    private EditText whatsappPhoneInput;

    private Button sendCustomNotificationButton;
    private Button testLowAttendanceButton;
    private Button generateButton;
    private Button resetButton;

    private boolean operationInProgress;
    private Preset selectedPreset = Preset.CUSTOM;
    @Nullable
    private WhatsAppConfigRepository.ListenerHandle whatsAppStatusListener;
    @Nullable
    private WhatsAppBotStatus latestBotStatus;
    private boolean hasBotStatus;
    private String pendingWhatsAppCommandId = "";
    private String phoneDeliverySummary = "";
    @Nullable
    private ValidatedNotification pendingNotificationRequest;
    @Nullable
    private Runnable pendingNotificationAction;
    private ActivityResultLauncher<String> notificationPermissionLauncher;

    @Override
    protected boolean requiresTesterAuthorization() {
        return true;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_test_lab);
        bindBackButton(R.id.btnBackTestLab);

        projectText = findViewById(R.id.testLabProject);
        diagnosticsText = findViewById(R.id.testLabDiagnostics);
        actionStatusText = findViewById(R.id.testLabActionStatus);
        whatsappBotStateText = findViewById(R.id.txtTestWhatsappBotState);
        statusText = findViewById(R.id.testLabStatus);
        countsText = findViewById(R.id.testLabCounts);
        sampleUsersText = findViewById(R.id.testLabSampleUsers);
        shiftCountsText = findViewById(R.id.testLabShiftCounts);

        presetSpinner = findViewById(R.id.spinnerTestNotifPreset);
        titleInput = findViewById(R.id.inputTestNotifTitle);
        bodyInput = findViewById(R.id.inputTestNotifBody);
        sendPhoneCheck = findViewById(R.id.checkTestSendPhone);
        sendWhatsAppCheck = findViewById(R.id.checkTestSendWhatsApp);
        whatsappPhoneLayout = findViewById(R.id.layoutTestWhatsappPhone);
        whatsappPhoneInput = findViewById(R.id.inputTestWhatsappPhone);

        sendCustomNotificationButton = findViewById(R.id.btnSendCustomTestNotification);
        testLowAttendanceButton = findViewById(R.id.btnTestLowAttendanceAlert);
        Button openWhatsappButton = findViewById(R.id.btnOpenWhatsappSetupFromLab);
        generateButton = findViewById(R.id.btnGenerateTestData);
        resetButton = findViewById(R.id.btnResetTestData);

        notificationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    renderDiagnostics();
                    if (pendingNotificationRequest != null) {
                        ValidatedNotification request = pendingNotificationRequest;
                        pendingNotificationRequest = null;
                        if (granted || request.isSendToWhatsApp()) {
                            dispatchValidatedNotification(request, granted);
                        } else {
                            String deniedMessage = "Permissão de notificações negada.";
                            actionStatusText.setText(deniedMessage);
                            showLongToast(deniedMessage);
                        }
                        return;
                    }
                    if (granted && pendingNotificationAction != null) {
                        Runnable action = pendingNotificationAction;
                        pendingNotificationAction = null;
                        action.run();
                    } else if (!granted) {
                        pendingNotificationAction = null;
                        showLongToast("Permissão de notificações negada.");
                    }
                }
        );

        String projectId = FirebaseApp.getInstance().getOptions().getProjectId();
        projectText.setText(getString(
                R.string.test_lab_active_project,
                projectId == null || projectId.trim().isEmpty() ? "desconhecido" : projectId
        ));

        setupNotificationComposerControls();
        sendCustomNotificationButton.setOnClickListener(v -> handleSendCustomNotification());
        testLowAttendanceButton.setOnClickListener(v -> runWithNotificationPermission(this::triggerLowAttendanceTest));
        openWhatsappButton.setOnClickListener(v ->
                startActivity(new Intent(this, WhatsAppSetupActivity.class))
        );
        generateButton.setOnClickListener(v -> createTestData());
        resetButton.setOnClickListener(v -> confirmReset());

        renderDiagnostics();
        loadSavedTesterPhone();
        loadSummary();
    }

    @Override
    protected void onStart() {
        super.onStart();
        startObservingWhatsAppStatus();
    }

    @Override
    protected void onStop() {
        stopObservingWhatsAppStatus();
        super.onStop();
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderDiagnostics();
        renderWhatsAppBotState();
    }

    private void setupNotificationComposerControls() {
        Preset[] presets = Preset.values();
        String[] labels = new String[presets.length];
        for (int i = 0; i < presets.length; i++) {
            labels[i] = presets[i].getLabel();
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                R.layout.item_spinner_selected,
                labels
        );
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        presetSpinner.setAdapter(adapter);
        presetSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < presets.length) {
                    applyPreset(presets[position]);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        applyPreset(Preset.CUSTOM);

        sendWhatsAppCheck.setOnCheckedChangeListener((buttonView, isChecked) -> {
            int visibility = isChecked ? View.VISIBLE : View.GONE;
            whatsappPhoneLayout.setVisibility(visibility);
            whatsappBotStateText.setVisibility(visibility);
            if (isChecked) {
                renderWhatsAppBotState();
            }
        });
    }

    private void applyPreset(Preset preset) {
        selectedPreset = preset;
        titleInput.setText(preset.getDefaultTitle());
        bodyInput.setText(preset.getDefaultBody());
    }

    private void loadSavedTesterPhone() {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null) {
            return;
        }
        userRepository.getProfile(currentUser.getUid(), currentUser.getEmail(), new ResultCallback<UserProfile>() {
            @Override
            public void onSuccess(@Nullable UserProfile profile) {
                if (isFinishing() || isDestroyed() || profile == null || !profile.hasPhoneNumber()) {
                    return;
                }
                String current = whatsappPhoneInput.getText() == null
                        ? ""
                        : whatsappPhoneInput.getText().toString().trim();
                if (current.isEmpty()) {
                    whatsappPhoneInput.setText(profile.getPhoneNumber());
                }
            }

            @Override
            public void onError(Exception error) {
            }
        });
    }

    private void startObservingWhatsAppStatus() {
        if (whatsAppStatusListener != null) {
            return;
        }
        whatsAppStatusListener = whatsAppConfigRepository.observeStatus(new ResultCallback<WhatsAppBotStatus>() {
            @Override
            public void onSuccess(WhatsAppBotStatus status) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                latestBotStatus = status != null ? status : WhatsAppBotStatus.offline();
                hasBotStatus = true;
                renderWhatsAppBotState();
                reconcilePendingWhatsAppCommand(latestBotStatus);
            }

            @Override
            public void onError(Exception error) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                hasBotStatus = false;
                whatsappBotStateText.setText("Não foi possível ler o estado do bot WhatsApp.");
            }
        });
    }

    private void stopObservingWhatsAppStatus() {
        if (whatsAppStatusListener != null) {
            whatsAppStatusListener.remove();
            whatsAppStatusListener = null;
        }
    }

    private void renderWhatsAppBotState() {
        if (whatsappBotStateText == null) {
            return;
        }
        if (!hasBotStatus || latestBotStatus == null) {
            whatsappBotStateText.setText("A verificar estado do bot WhatsApp…");
            return;
        }
        long now = System.currentTimeMillis();
        if (!latestBotStatus.isServerReachable(now)) {
            whatsappBotStateText.setText("Estado WhatsApp: bot offline.");
        } else if (latestBotStatus.getEffectiveState(now).isConnected()) {
            String phone = latestBotStatus.getConnectedPhone();
            whatsappBotStateText.setText(phone.isEmpty()
                    ? "Estado WhatsApp: ligado e pronto a enviar."
                    : "Estado WhatsApp: ligado (" + phone + ").");
        } else {
            whatsappBotStateText.setText("Estado WhatsApp: sessão por ligar. Abre Configurar WhatsApp.");
        }
    }

    private void handleSendCustomNotification() {
        if (!pendingWhatsAppCommandId.isEmpty()) {
            return;
        }
        ValidatedNotification validated;
        try {
            validated = TesterNotificationComposer.validateRequest(
                    sendPhoneCheck.isChecked(),
                    sendWhatsAppCheck.isChecked(),
                    titleInput.getText() == null ? "" : titleInput.getText().toString(),
                    bodyInput.getText() == null ? "" : bodyInput.getText().toString(),
                    whatsappPhoneInput.getText() == null ? "" : whatsappPhoneInput.getText().toString(),
                    selectedPreset
            );
        } catch (IllegalArgumentException error) {
            String message = error.getMessage() != null ? error.getMessage() : "Dados inválidos.";
            actionStatusText.setText(message);
            showLongToast(message);
            return;
        }

        if (validated.isSendToPhone()
                && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !ShiftReminderScheduler.hasNotificationPermission(this)) {
            pendingNotificationRequest = validated;
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        dispatchValidatedNotification(validated, true);
    }

    private void dispatchValidatedNotification(ValidatedNotification request, boolean phonePermissionGranted) {
        phoneDeliverySummary = "";
        if (request.isSendToPhone()) {
            if (phonePermissionGranted) {
                boolean sent = ShiftReminderScheduler.sendCustomTestNotification(
                        this,
                        request.getTitle(),
                        request.getBody(),
                        request.isHighPriorityChannel()
                );
                phoneDeliverySummary = sent
                        ? "Telemóvel: notificação enviada."
                        : "Telemóvel: notificações bloqueadas nas definições.";
            } else {
                phoneDeliverySummary = "Telemóvel: permissão de notificações negada.";
            }
        }

        if (!request.isSendToWhatsApp()) {
            actionStatusText.setText(phoneDeliverySummary);
            showShortToast(phoneDeliverySummary);
            return;
        }

        long now = System.currentTimeMillis();
        if (hasBotStatus && latestBotStatus != null
                && (!latestBotStatus.isServerReachable(now)
                || !latestBotStatus.getEffectiveState(now).isConnected())) {
            String msg = combineStatus(
                    phoneDeliverySummary,
                    "WhatsApp: bot offline ou sessão por ligar — abre Configurar WhatsApp."
            );
            actionStatusText.setText(msg);
            showLongToast(msg);
            return;
        }

        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null) {
            String msg = combineStatus(phoneDeliverySummary, "WhatsApp: sessão expirada.");
            actionStatusText.setText(msg);
            showLongToast(msg);
            return;
        }

        sendCustomNotificationButton.setEnabled(false);
        pendingWhatsAppCommandId = "sending";
        actionStatusText.setText(combineStatus(
                phoneDeliverySummary,
                "WhatsApp: a enviar para +" + request.getNormalizedPhone() + "…"
        ));

        whatsAppConfigRepository.sendDirectTestMessage(
                request.getNormalizedPhone(),
                request.getWhatsAppMessage(),
                currentUser.getUid(),
                new ResultCallback<String>() {
                    @Override
                    public void onSuccess(String requestId) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        pendingWhatsAppCommandId = requestId != null ? requestId : "";
                        if (pendingWhatsAppCommandId.isEmpty()) {
                            sendCustomNotificationButton.setEnabled(true);
                        }
                    }

                    @Override
                    public void onError(Exception error) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        pendingWhatsAppCommandId = "";
                        sendCustomNotificationButton.setEnabled(true);
                        String msg = combineStatus(
                                phoneDeliverySummary,
                                "WhatsApp: " + FirestoreErrorMapper.toUserMessage(
                                        error,
                                        "Não foi possível enviar para o WhatsApp."
                                )
                        );
                        actionStatusText.setText(msg);
                        showLongToast(msg);
                    }
                }
        );
    }

    private void reconcilePendingWhatsAppCommand(WhatsAppBotStatus status) {
        if (pendingWhatsAppCommandId.isEmpty() || "sending".equals(pendingWhatsAppCommandId)) {
            return;
        }
        if (!pendingWhatsAppCommandId.equals(status.getLastCommandId())) {
            return;
        }
        String cmdStatus = status.getLastCommandStatus();
        String cmdMessage = status.getLastCommandMessage();
        if ("OK".equalsIgnoreCase(cmdStatus)) {
            pendingWhatsAppCommandId = "";
            sendCustomNotificationButton.setEnabled(true);
            String msg = combineStatus(
                    phoneDeliverySummary,
                    cmdMessage.isEmpty() ? "WhatsApp: mensagem de teste enviada!" : "WhatsApp: " + cmdMessage
            );
            actionStatusText.setText(msg);
            showLongToast(msg);
        } else if ("ERROR".equalsIgnoreCase(cmdStatus)) {
            pendingWhatsAppCommandId = "";
            sendCustomNotificationButton.setEnabled(true);
            String msg = combineStatus(
                    phoneDeliverySummary,
                    cmdMessage.isEmpty()
                            ? "WhatsApp: não foi possível enviar a mensagem."
                            : "WhatsApp: " + cmdMessage
            );
            actionStatusText.setText(msg);
            showLongToast(msg);
        } else if ("RUNNING".equalsIgnoreCase(cmdStatus)) {
            actionStatusText.setText(combineStatus(
                    phoneDeliverySummary,
                    cmdMessage.isEmpty() ? "WhatsApp: a processar pedido…" : "WhatsApp: " + cmdMessage
            ));
        }
    }

    private static String combineStatus(String first, String second) {
        if (first == null || first.isEmpty()) {
            return second == null ? "" : second;
        }
        if (second == null || second.isEmpty()) {
            return first;
        }
        return first + "\n" + second;
    }

    private void renderDiagnostics() {
        AuthenticatedUser user = getCurrentAuthenticatedUser();
        String uid = user != null ? user.getUid() : "";
        String shortUid = uid.length() > 8 ? uid.substring(0, 8) + "…" : (uid.isEmpty() ? "-" : uid);
        String roleName = user != null ? user.getRole().name() : "UNKNOWN";
        boolean hasPermission = ShiftReminderScheduler.hasNotificationPermission(this);
        int scheduledReminders = ShiftReminderPreferences.getEntries(this).size();
        boolean adminAlerts = ShiftReminderPreferences.isAdminAlertsEnabled(this);

        diagnosticsText.setText(
                "Role: " + roleName
                        + "\nUID: " + shortUid
                        + "\nNotificações: " + (hasPermission ? "Concedida" : "Negada")
                        + "\nLembretes locais agendados: " + scheduledReminders
                        + "\nAlerta diário 16:00: " + (adminAlerts ? "Ativo" : "Inativo")
        );
    }

    private void runWithNotificationPermission(Runnable action) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !ShiftReminderScheduler.hasNotificationPermission(this)) {
            pendingNotificationAction = action;
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
            return;
        }
        action.run();
    }

    private void triggerLowAttendanceTest() {
        testLowAttendanceButton.setEnabled(false);
        actionStatusText.setText("A verificar turnos abertos de hoje…");

        AdminLowAttendanceReceiver.runAttendanceCheckNow(this, true, new ResultCallback<String>() {
            @Override
            public void onSuccess(String summary) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                testLowAttendanceButton.setEnabled(true);
                actionStatusText.setText(summary);
                showLongToast(summary);
            }

            @Override
            public void onError(Exception error) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                testLowAttendanceButton.setEnabled(true);
                String msg = error != null && error.getMessage() != null
                        ? error.getMessage()
                        : "Erro ao verificar turnos de hoje.";
                actionStatusText.setText(msg);
                showLongToast(msg);
            }
        });
    }

    private void createTestData() {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null || operationInProgress) {
            return;
        }

        setOperationInProgress(true);
        statusText.setText(R.string.test_lab_generating);
        testDataRepository.createDemoData(currentUser.getUid(), new ResultCallback<TestDataSummary>() {
            @Override
            public void onSuccess(TestDataSummary summary) {
                setOperationInProgress(false);
                statusText.setText(R.string.test_lab_generated);
                renderSummary(summary);
            }

            @Override
            public void onError(Exception error) {
                setOperationInProgress(false);
                statusText.setText(R.string.test_lab_error);
                showLongToast(error.getMessage() == null
                        ? getString(R.string.test_lab_error)
                        : error.getMessage());
                loadSummary();
            }
        });
    }

    private void confirmReset() {
        if (operationInProgress) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.test_lab_reset_title)
                .setMessage(R.string.test_lab_reset_confirmation)
                .setNegativeButton(R.string.test_lab_cancel, null)
                .setPositiveButton(R.string.test_lab_reset, (dialog, which) -> resetTestData())
                .show();
    }

    private void resetTestData() {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null || operationInProgress) {
            return;
        }

        setOperationInProgress(true);
        statusText.setText(R.string.test_lab_resetting);
        testDataRepository.resetDemoData(currentUser.getUid(), new ResultCallback<Integer>() {
            @Override
            public void onSuccess(Integer deletedCount) {
                setOperationInProgress(false);
                statusText.setText(getString(R.string.test_lab_reset_complete, deletedCount));
                renderSummary(new TestDataSummary(
                        0,
                        0,
                        0,
                        Collections.emptyList(),
                        Collections.emptyMap()
                ));
            }

            @Override
            public void onError(Exception error) {
                setOperationInProgress(false);
                statusText.setText(R.string.test_lab_error);
                showLongToast(error.getMessage() == null
                        ? getString(R.string.test_lab_error)
                        : error.getMessage());
                loadSummary();
            }
        });
    }

    private void loadSummary() {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null) {
            return;
        }
        testDataRepository.getDemoDataSummary(currentUser.getUid(), new ResultCallback<TestDataSummary>() {
            @Override
            public void onSuccess(TestDataSummary summary) {
                statusText.setText(R.string.test_lab_ready);
                renderSummary(summary);
            }

            @Override
            public void onError(Exception error) {
                statusText.setText(R.string.test_lab_error);
                showLongToast(error.getMessage() == null
                        ? getString(R.string.test_lab_error)
                        : error.getMessage());
            }
        });
    }

    private void renderSummary(TestDataSummary summary) {
        countsText.setText(getString(
                R.string.test_lab_counts,
                summary.getUserCount(),
                summary.getSignupCount(),
                summary.getBirthdayCount()
        ));
        sampleUsersText.setText(summary.getSampleUserNames().isEmpty()
                ? getString(R.string.test_lab_no_users)
                : getString(R.string.test_lab_sample_users,
                        android.text.TextUtils.join("\n", summary.getSampleUserNames())));

        if (summary.getSignupsByShift().isEmpty()) {
            shiftCountsText.setText(R.string.test_lab_no_signups);
        } else {
            StringBuilder details = new StringBuilder();
            for (Map.Entry<String, Integer> entry : summary.getSignupsByShift().entrySet()) {
                if (details.length() > 0) {
                    details.append('\n');
                }
                details.append(entry.getKey()).append(": ").append(entry.getValue());
            }
            shiftCountsText.setText(getString(R.string.test_lab_shift_counts, details.toString()));
        }
    }

    private void setOperationInProgress(boolean inProgress) {
        operationInProgress = inProgress;
        generateButton.setEnabled(!inProgress);
        resetButton.setEnabled(!inProgress);
        generateButton.setAlpha(inProgress ? 0.6f : 1f);
        resetButton.setAlpha(inProgress ? 0.6f : 1f);
    }
}

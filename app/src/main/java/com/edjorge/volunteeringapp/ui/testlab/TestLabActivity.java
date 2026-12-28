package com.edjorge.volunteeringapp.ui.testlab;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.TestDataSummary;
import com.edjorge.volunteeringapp.notifications.AdminLowAttendanceReceiver;
import com.edjorge.volunteeringapp.notifications.ShiftReminderPreferences;
import com.edjorge.volunteeringapp.notifications.ShiftReminderScheduler;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.TestDataRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseTestDataRepository;
import com.edjorge.volunteeringapp.ui.base.BaseActivity;
import com.edjorge.volunteeringapp.ui.birthday.WhatsAppSetupActivity;
import com.google.firebase.FirebaseApp;

import java.util.Collections;
import java.util.Map;

public final class TestLabActivity extends BaseActivity {

    private final TestDataRepository testDataRepository = new FirebaseTestDataRepository();

    private TextView projectText;
    private TextView diagnosticsText;
    private TextView actionStatusText;
    private TextView statusText;
    private TextView countsText;
    private TextView sampleUsersText;
    private TextView shiftCountsText;
    private Button generateButton;
    private Button resetButton;
    private Button testReminderButton;
    private Button testLowAttendanceButton;
    private boolean operationInProgress;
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
        statusText = findViewById(R.id.testLabStatus);
        countsText = findViewById(R.id.testLabCounts);
        sampleUsersText = findViewById(R.id.testLabSampleUsers);
        shiftCountsText = findViewById(R.id.testLabShiftCounts);
        generateButton = findViewById(R.id.btnGenerateTestData);
        resetButton = findViewById(R.id.btnResetTestData);
        testReminderButton = findViewById(R.id.btnTestShiftReminder);
        testLowAttendanceButton = findViewById(R.id.btnTestLowAttendanceAlert);
        Button openWhatsappButton = findViewById(R.id.btnOpenWhatsappSetupFromLab);

        notificationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    renderDiagnostics();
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

        testReminderButton.setOnClickListener(v -> runWithNotificationPermission(this::triggerTestReminder));
        testLowAttendanceButton.setOnClickListener(v -> runWithNotificationPermission(this::triggerLowAttendanceTest));
        openWhatsappButton.setOnClickListener(v ->
                startActivity(new Intent(this, WhatsAppSetupActivity.class))
        );
        generateButton.setOnClickListener(v -> createTestData());
        resetButton.setOnClickListener(v -> confirmReset());

        renderDiagnostics();
        loadSummary();
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderDiagnostics();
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

    private void triggerTestReminder() {
        boolean sent = ShiftReminderScheduler.sendTestReminderNotification(this);
        String message = sent
                ? "Notificação de lembrete enviada!"
                : "Não foi possível enviar (confirma as notificações nas definições).";
        actionStatusText.setText(message);
        showShortToast(message);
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

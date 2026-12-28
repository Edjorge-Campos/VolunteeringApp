package com.edjorge.volunteeringapp.ui.testlab;

import android.app.AlertDialog;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import com.google.firebase.FirebaseApp;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.TestDataSummary;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.TestDataRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseTestDataRepository;
import com.edjorge.volunteeringapp.ui.base.BaseActivity;

import java.util.Map;

public final class TestLabActivity extends BaseActivity {

    private final TestDataRepository testDataRepository = new FirebaseTestDataRepository();

    private TextView statusText;
    private TextView projectText;
    private TextView countsText;
    private TextView sampleUsersText;
    private TextView shiftCountsText;
    private Button generateButton;
    private Button resetButton;
    private boolean operationInProgress;

    @Override
    protected boolean requiresAdminAuthorization() {
        return true;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean isDebuggable = (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        if (!isDebuggable) {
            finish();
            return;
        }

        setContentView(R.layout.activity_test_lab);
        bindBackButton(R.id.btnBackTestLab);

        statusText = findViewById(R.id.testLabStatus);
        projectText = findViewById(R.id.testLabProject);
        countsText = findViewById(R.id.testLabCounts);
        sampleUsersText = findViewById(R.id.testLabSampleUsers);
        shiftCountsText = findViewById(R.id.testLabShiftCounts);
        generateButton = findViewById(R.id.btnGenerateTestData);
        resetButton = findViewById(R.id.btnResetTestData);
        String projectId = FirebaseApp.getInstance().getOptions().getProjectId();
        projectText.setText(getString(
                R.string.test_lab_active_project,
                projectId == null || projectId.trim().isEmpty() ? "desconhecido" : projectId
        ));

        generateButton.setOnClickListener(view -> createTestData());
        resetButton.setOnClickListener(view -> confirmReset());
        loadSummary();
    }

    private void createTestData() {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null || operationInProgress) {
            showLongToast("Inicia sessão como administrador para continuar.");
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
            showLongToast("Inicia sessão como administrador para continuar.");
            return;
        }

        setOperationInProgress(true);
        statusText.setText(R.string.test_lab_resetting);
        testDataRepository.resetDemoData(currentUser.getUid(), new ResultCallback<Integer>() {
            @Override
            public void onSuccess(Integer deletedCount) {
                setOperationInProgress(false);
                statusText.setText(getString(R.string.test_lab_reset_complete, deletedCount));
                renderSummary(new TestDataSummary(0, 0, 0,
                        java.util.Collections.emptyList(), java.util.Collections.emptyMap()));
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

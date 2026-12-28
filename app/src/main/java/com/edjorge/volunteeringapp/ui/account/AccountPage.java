package com.edjorge.volunteeringapp.ui.account;

import android.Manifest;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.domain.PhoneValidator;
import com.edjorge.volunteeringapp.domain.ShiftReminderCalculator;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.Shift;
import com.edjorge.volunteeringapp.model.UserProfile;
import com.edjorge.volunteeringapp.model.WeeklyAvailability;
import com.edjorge.volunteeringapp.model.enums.UserRole;
import com.edjorge.volunteeringapp.notifications.AdminLowAttendanceScheduler;
import com.edjorge.volunteeringapp.notifications.ShiftReminderPreferences;
import com.edjorge.volunteeringapp.notifications.ShiftReminderScheduler;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.ShiftRepository;
import com.edjorge.volunteeringapp.repository.UserRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseShiftRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseUserRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirestoreErrorMapper;
import com.edjorge.volunteeringapp.ui.base.BaseActivity;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.List;
import java.util.Set;

public class AccountPage extends BaseActivity {

    private static final String DEFAULT_USER_LABEL = "Utilizador";
    private static final String UNDEFINED_AVAILABILITY_LABEL = "Por definir";

    private final UserRepository userRepository = new FirebaseUserRepository();
    private final ShiftRepository shiftRepository = new FirebaseShiftRepository();

    private EditText phoneNumberInput;
    private TextView displayNameText;
    private TextView emailText;
    private TextView roleLabelText;
    private TextView availabilityText;
    private Button savePhoneButton;
    private Button logoutButton;

    private SwitchMaterial switchShiftReminders;
    private Spinner spinnerReminderLeadTime;
    private TextView txtReminderStatus;
    private boolean initializingReminderUi;
    private ActivityResultLauncher<String> notificationPermissionLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_account_page);
        bindBackButton(R.id.btnBackAccount);

        phoneNumberInput = findViewById(R.id.phonenumber);
        displayNameText = findViewById(R.id.name);
        emailText = findViewById(R.id.accountEmail);
        roleLabelText = findViewById(R.id.accountRoleLabel);
        availabilityText = findViewById(R.id.availability);
        logoutButton = findViewById(R.id.LogoutButton);
        savePhoneButton = findViewById(R.id.btnSave);

        switchShiftReminders = findViewById(R.id.switchShiftReminders);
        spinnerReminderLeadTime = findViewById(R.id.spinnerReminderLeadTime);
        txtReminderStatus = findViewById(R.id.txtReminderStatus);

        notificationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) {
                        ShiftReminderScheduler.rescheduleAll(this);
                        syncSubscribedShiftReminders();
                    }
                    updateReminderStatusText();
                }
        );

        setupReminderControls();
        loadUserProfile();

        savePhoneButton.setOnClickListener(v -> savePhoneNumber());
        logoutButton.setOnClickListener(v -> logout());
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateReminderStatusText();
    }

    private void setupReminderControls() {
        initializingReminderUi = true;

        boolean enabled = ShiftReminderPreferences.isEnabled(this);
        switchShiftReminders.setChecked(enabled);
        spinnerReminderLeadTime.setEnabled(enabled);

        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
                this,
                R.array.reminder_lead_time_labels,
                R.layout.item_spinner_selected
        );
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        spinnerReminderLeadTime.setAdapter(adapter);

        int currentLead = ShiftReminderPreferences.getLeadMinutes(this);
        spinnerReminderLeadTime.setSelection(ShiftReminderCalculator.indexOfLeadMinutes(currentLead), false);

        switchShiftReminders.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (initializingReminderUi) {
                return;
            }
            ShiftReminderPreferences.setEnabled(this, isChecked);
            spinnerReminderLeadTime.setEnabled(isChecked);
            if (isChecked) {
                requestNotificationPermissionIfNeeded();
                ShiftReminderScheduler.rescheduleAll(this);
                syncSubscribedShiftReminders();
            } else {
                ShiftReminderScheduler.rescheduleAll(this);
            }
            updateReminderStatusText();
        });

        spinnerReminderLeadTime.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (initializingReminderUi) {
                    return;
                }
                if (position < 0 || position >= ShiftReminderCalculator.LEAD_TIME_OPTIONS_MINUTES.length) {
                    return;
                }
                int selectedMinutes = ShiftReminderCalculator.LEAD_TIME_OPTIONS_MINUTES[position];
                if (selectedMinutes == ShiftReminderPreferences.getLeadMinutes(AccountPage.this)) {
                    return;
                }
                ShiftReminderPreferences.setLeadMinutes(AccountPage.this, selectedMinutes);
                if (ShiftReminderPreferences.isEnabled(AccountPage.this)) {
                    requestNotificationPermissionIfNeeded();
                    ShiftReminderScheduler.rescheduleAll(AccountPage.this);
                    syncSubscribedShiftReminders();
                }
                updateReminderStatusText();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        initializingReminderUi = false;
        updateReminderStatusText();
        syncSubscribedShiftReminders();
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !ShiftReminderScheduler.hasNotificationPermission(this)) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void syncSubscribedShiftReminders() {
        AuthenticatedUser user = getCurrentAuthenticatedUser();
        if (user == null) {
            return;
        }
        shiftRepository.getAllOpenShifts(new ResultCallback<List<Shift>>() {
            @Override
            public void onSuccess(List<Shift> allOpenShifts) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (allOpenShifts == null || allOpenShifts.isEmpty()) {
                    ShiftReminderScheduler.syncSubscribedShifts(
                            AccountPage.this,
                            allOpenShifts,
                            java.util.Collections.emptySet()
                    );
                    updateReminderStatusText();
                    return;
                }
                shiftRepository.getSubscribedShiftIds(
                        user.getUid(),
                        allOpenShifts,
                        new ResultCallback<Set<String>>() {
                            @Override
                            public void onSuccess(Set<String> subscribedShiftIds) {
                                if (isFinishing() || isDestroyed()) {
                                    return;
                                }
                                ShiftReminderScheduler.syncSubscribedShifts(
                                        AccountPage.this,
                                        allOpenShifts,
                                        subscribedShiftIds
                                );
                                updateReminderStatusText();
                            }

                            @Override
                            public void onError(Exception error) {
                            }
                        }
                );
            }

            @Override
            public void onError(Exception error) {
            }
        });
    }

    private void updateReminderStatusText() {
        if (txtReminderStatus == null) {
            return;
        }
        if (!ShiftReminderPreferences.isEnabled(this)) {
            txtReminderStatus.setText(R.string.account_reminders_disabled);
            return;
        }
        if (!ShiftReminderScheduler.hasNotificationPermission(this)) {
            txtReminderStatus.setText(R.string.account_reminders_permission_denied);
            return;
        }
        int count = ShiftReminderPreferences.getEntries(this).size();
        if (count == 0) {
            txtReminderStatus.setText(R.string.account_reminders_none);
        } else {
            txtReminderStatus.setText(getResources().getQuantityString(
                    R.plurals.account_reminders_active_count,
                    count,
                    count
            ));
        }
    }

    private void loadUserProfile() {
        AuthenticatedUser user = getCurrentAuthenticatedUser();
        if (user == null) {
            return;
        }

        if (emailText != null && !user.getEmail().isEmpty()) {
            emailText.setText(user.getEmail());
            emailText.setVisibility(View.VISIBLE);
        }
        renderRoleLabel(user.getRole());
        authRepository.resolveCurrentUserRole(new ResultCallback<UserRole>() {
            @Override
            public void onSuccess(UserRole role) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                renderRoleLabel(role != null ? role : UserRole.VOLUNTEER);
            }

            @Override
            public void onError(Exception error) {
            }
        });

        userRepository.getProfile(user.getUid(), user.getEmail(), new ResultCallback<UserProfile>() {
            @Override
            public void onSuccess(@Nullable UserProfile profile) {
                if (profile == null) {
                    displayNameText.setText(
                            !user.getEmail().isEmpty() ? user.getEmail() : DEFAULT_USER_LABEL
                    );
                    renderAvailabilityBadge(availabilityText, WeeklyAvailability.empty(), UNDEFINED_AVAILABILITY_LABEL);
                    return;
                }

                displayNameText.setText(profile.getEffectiveDisplayName(DEFAULT_USER_LABEL));
                if (profile.hasPhoneNumber()) {
                    phoneNumberInput.setText(profile.getPhoneNumber());
                }
                renderAvailabilityBadge(
                        availabilityText,
                        profile.getWeeklyAvailability(),
                        UNDEFINED_AVAILABILITY_LABEL
                );
            }

            @Override
            public void onError(Exception error) {
                showShortToast(FirestoreErrorMapper.toUserMessage(
                        error,
                        "Não foi possível carregar os dados do perfil."
                ));
            }
        });
    }

    private void renderRoleLabel(UserRole role) {
        if (roleLabelText == null) {
            return;
        }
        if (role != null && role.isTester()) {
            roleLabelText.setText("Conta · Tester");
            roleLabelText.setTextColor(getColorCompat(R.color.status_subscribed_text));
        } else if (role != null && role.isAdmin()) {
            roleLabelText.setText("Conta · Administrador");
            roleLabelText.setTextColor(getColorCompat(R.color.secondary));
        } else {
            roleLabelText.setText("Conta · Voluntário");
            roleLabelText.setTextColor(getColorCompat(R.color.primary));
        }
    }

    private void savePhoneNumber() {
        String number = phoneNumberInput.getText().toString().trim();
        String validationError = PhoneValidator.validate(number);
        if (validationError != null) {
            showShortToast(validationError);
            return;
        }

        AuthenticatedUser user = getCurrentAuthenticatedUser();
        if (user == null) {
            showShortToast("Sessão expirada. Inicia sessão novamente.");
            navigateToLoginClearingTask();
            return;
        }

        savePhoneButton.setEnabled(false);
        userRepository.updatePhoneNumber(user.getUid(), number, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                savePhoneButton.setEnabled(true);
                showShortToast("Guardado na base de dados");
            }

            @Override
            public void onError(Exception error) {
                savePhoneButton.setEnabled(true);
                showShortToast(FirestoreErrorMapper.toUserMessage(
                        error,
                        "Não foi possível guardar o número de telemóvel."
                ));
            }
        });
    }

    private void logout() {
        phoneNumberInput.setText("");
        if (displayNameText != null) {
            displayNameText.setText("");
        }
        if (emailText != null) {
            emailText.setText("");
        }
        ShiftReminderScheduler.clearAll(this);
        AdminLowAttendanceScheduler.clear(this);
        authRepository.signOut();
        showShortToast("Sessão terminada");
        navigateToLoginClearingTask();
    }
}

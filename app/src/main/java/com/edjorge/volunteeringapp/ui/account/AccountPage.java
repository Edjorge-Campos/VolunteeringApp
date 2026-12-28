package com.edjorge.volunteeringapp.ui.account;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.domain.PhoneValidator;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.UserProfile;
import com.edjorge.volunteeringapp.model.WeeklyAvailability;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.UserRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseUserRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirestoreErrorMapper;
import com.edjorge.volunteeringapp.ui.base.BaseActivity;

public class AccountPage extends BaseActivity {

    private static final String DEFAULT_USER_LABEL = "Utilizador";
    private static final String UNDEFINED_AVAILABILITY_LABEL = "Por definir";

    private final UserRepository userRepository = new FirebaseUserRepository();

    private EditText phoneNumberInput;
    private TextView displayNameText;
    private TextView emailText;
    private TextView availabilityText;
    private Button savePhoneButton;
    private Button logoutButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_account_page);
        bindBackButton(R.id.btnBackAccount);

        phoneNumberInput = findViewById(R.id.phonenumber);
        displayNameText = findViewById(R.id.name);
        emailText = findViewById(R.id.accountEmail);
        availabilityText = findViewById(R.id.availability);
        logoutButton = findViewById(R.id.LogoutButton);
        savePhoneButton = findViewById(R.id.btnSave);

        loadUserProfile();

        savePhoneButton.setOnClickListener(v -> savePhoneNumber());
        logoutButton.setOnClickListener(v -> logout());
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
        authRepository.signOut();
        showShortToast("Sessão terminada");
        navigateToLoginClearingTask();
    }
}

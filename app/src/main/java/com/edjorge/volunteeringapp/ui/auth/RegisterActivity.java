package com.edjorge.volunteeringapp.ui.auth;

import static android.view.View.GONE;
import static android.view.View.VISIBLE;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.domain.RegisterAccountUseCase;
import com.edjorge.volunteeringapp.domain.RegisterFormState;
import com.edjorge.volunteeringapp.domain.RegisterRequestCoordinator;
import com.edjorge.volunteeringapp.domain.RegisterState;
import com.edjorge.volunteeringapp.domain.RegisterValidationResult;
import com.edjorge.volunteeringapp.model.RegisterCredentials;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseUserRepository;
import com.edjorge.volunteeringapp.ui.base.BaseActivity;
import com.edjorge.volunteeringapp.ui.common.SimpleTextWatcher;
import com.google.android.material.textfield.TextInputLayout;

public class RegisterActivity extends BaseActivity {

    private RegisterAccountUseCase registerAccountUseCase;
    private RegisterRequestCoordinator requestCoordinator;
    private RegisterFormState formState = RegisterFormState.initial();

    private EditText nameInput;
    private EditText emailInput;
    private EditText passwordInput;
    private EditText confirmationInput;
    private TextInputLayout nameLayout;
    private TextInputLayout emailLayout;
    private TextInputLayout passwordLayout;
    private TextInputLayout confirmationLayout;
    private Button registerButton;
    private View loginLink;
    private TextView messageView;

    @Override
    protected boolean requiresAuthentication() {
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        registerAccountUseCase = new RegisterAccountUseCase(authRepository, new FirebaseUserRepository());
        requestCoordinator = new RegisterRequestCoordinator(registerAccountUseCase);

        setContentView(R.layout.activity_register);
        bindBackButton(R.id.btnBackRegister);

        nameInput = findViewById(R.id.registerName);
        emailInput = findViewById(R.id.registerEmail);
        passwordInput = findViewById(R.id.registerPassword);
        confirmationInput = findViewById(R.id.registerPasswordConfirmation);
        nameLayout = findViewById(R.id.registerNameLayout);
        emailLayout = findViewById(R.id.registerEmailLayout);
        passwordLayout = findViewById(R.id.registerPasswordLayout);
        confirmationLayout = findViewById(R.id.registerPasswordConfirmationLayout);
        registerButton = findViewById(R.id.registerButton);
        loginLink = findViewById(R.id.loginLink);
        messageView = findViewById(R.id.registerMessage);

        SimpleTextWatcher watcher = text -> {
            messageView.setVisibility(GONE);
            if (formState.isSubmitAttempted()) {
                formState = formState.afterValidation(registerAccountUseCase.validate(readCredentials()));
                renderValidation();
            }
        };
        nameInput.addTextChangedListener(watcher);
        emailInput.addTextChangedListener(watcher);
        passwordInput.addTextChangedListener(watcher);
        confirmationInput.addTextChangedListener(watcher);

        registerButton.setEnabled(true);
        registerButton.setOnClickListener(view -> register());
        loginLink.setOnClickListener(view -> finish());
    }

    private void register() {
        if (requestCoordinator.getState().getStatus() == RegisterState.Status.LOADING) {
            return;
        }
        messageView.setVisibility(GONE);
        RegisterCredentials credentials = readCredentials();
        RegisterValidationResult validation = registerAccountUseCase.validate(credentials);
        formState = formState.afterValidation(validation);
        renderValidation();
        if (!validation.isValid()) {
            return;
        }
        requestCoordinator.submit(credentials, this::onStateChanged);
    }

    private void onStateChanged(RegisterState state) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        boolean loading = state.getStatus() == RegisterState.Status.LOADING;
        registerButton.setEnabled(!loading);
        registerButton.setText(loading ? R.string.register_submitting : R.string.register_button);
        loginLink.setEnabled(!loading);

        if (state.getStatus() == RegisterState.Status.SUCCESS) {
            String registeredName = nameInput.getText().toString().trim();
            passwordInput.setText("");
            confirmationInput.setText("");
            showShortToast(state.getMessage());
            Intent intent = new Intent(this, RegisterMenu.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            intent.putExtra(RegisterMenu.EXTRA_INITIAL_NAME, registeredName);
            startActivity(intent);
            finish();
        } else if (state.getStatus() == RegisterState.Status.ERROR) {
            showMessage(state.getMessage());
            showLongToast(state.getMessage());
        }
    }

    private RegisterCredentials readCredentials() {
        return new RegisterCredentials(
                nameInput.getText().toString(),
                emailInput.getText().toString(),
                passwordInput.getText().toString(),
                confirmationInput.getText().toString()
        );
    }

    private void renderValidation() {
        RegisterValidationResult validation = formState.getValidation();
        nameLayout.setError(validation.getNameError());
        emailLayout.setError(validation.getEmailError());
        passwordLayout.setError(validation.getPasswordError());
        confirmationLayout.setError(validation.getConfirmationError());
    }

    private void showMessage(String text) {
        messageView.setText(text);
        messageView.setVisibility(VISIBLE);
    }
}

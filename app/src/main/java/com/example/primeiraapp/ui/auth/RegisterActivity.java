package com.example.primeiraapp.ui.auth;

import static android.view.View.VISIBLE;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.example.primeiraapp.R;
import com.example.primeiraapp.domain.RegisterAccountUseCase;
import com.example.primeiraapp.domain.RegisterFormState;
import com.example.primeiraapp.domain.RegisterRequestCoordinator;
import com.example.primeiraapp.domain.RegisterState;
import com.example.primeiraapp.domain.RegisterValidationResult;
import com.example.primeiraapp.model.RegisterCredentials;
import com.example.primeiraapp.ui.base.BaseActivity;
import com.example.primeiraapp.ui.common.SimpleTextWatcher;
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
    private TextView messageView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        registerAccountUseCase = new RegisterAccountUseCase(authRepository);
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
        messageView = findViewById(R.id.registerMessage);

        SimpleTextWatcher watcher = text -> updateValidation(formState.isSubmitAttempted());
        nameInput.addTextChangedListener(watcher);
        emailInput.addTextChangedListener(watcher);
        passwordInput.addTextChangedListener(watcher);
        confirmationInput.addTextChangedListener(watcher);
        updateValidation(formState.isSubmitAttempted());

        registerButton.setOnClickListener(view -> register());
        findViewById(R.id.loginLink).setOnClickListener(view -> finish());
    }

    private void register() {
        if (requestCoordinator.getState().getStatus() == RegisterState.Status.LOADING) {
            return;
        }
        RegisterCredentials credentials = readCredentials();
        RegisterValidationResult validation = registerAccountUseCase.validate(credentials);
        formState = formState.afterValidation(validation);
        renderValidation();
        requestCoordinator.submit(credentials, this::onStateChanged);
    }

    private void onStateChanged(RegisterState state) {
        boolean loading = state.getStatus() == RegisterState.Status.LOADING;
        registerButton.setEnabled(!loading && registerAccountUseCase.validate(readCredentials()).isValid());
        registerButton.setText(loading ? R.string.register_submitting : R.string.register_button);

        if (state.getStatus() == RegisterState.Status.SUCCESS) {
            showShortToast(state.getMessage());
            startActivity(new Intent(this, RegisterMenu.class));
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

    private void updateValidation(boolean showErrors) {
        RegisterValidationResult validation = registerAccountUseCase.validate(readCredentials());
        if (showErrors) {
            formState = formState.afterValidation(validation);
            renderValidation();
        } else {
            clearValidation();
        }
        if (requestCoordinator.getState().getStatus() != RegisterState.Status.LOADING) {
            registerButton.setEnabled(validation.isValid());
        }
    }

    private void renderValidation() {
        RegisterValidationResult validation = formState.getValidation();
        nameLayout.setError(validation.getNameError());
        emailLayout.setError(validation.getEmailError());
        passwordLayout.setError(validation.getPasswordError());
        confirmationLayout.setError(validation.getConfirmationError());
    }

    private void clearValidation() {
        nameLayout.setError(null);
        emailLayout.setError(null);
        passwordLayout.setError(null);
        confirmationLayout.setError(null);
    }

    private void showMessage(String text) {
        messageView.setText(text);
        messageView.setVisibility(VISIBLE);
    }
}

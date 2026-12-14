package com.example.primeiraapp.ui.auth;

import static android.view.View.VISIBLE;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.example.primeiraapp.R;
import com.example.primeiraapp.domain.LoginFormState;
import com.example.primeiraapp.domain.LoginUseCase;
import com.example.primeiraapp.domain.LoginValidationResult;
import com.example.primeiraapp.model.AuthenticatedUser;
import com.example.primeiraapp.model.LoginCredentials;
import com.example.primeiraapp.repository.ResultCallback;
import com.example.primeiraapp.ui.base.BaseActivity;
import com.example.primeiraapp.ui.common.SimpleTextWatcher;
import com.google.android.material.textfield.TextInputLayout;

public class LoginActivity extends BaseActivity {

    private LoginUseCase loginUseCase;
    private LoginFormState formState = LoginFormState.initial();

    private EditText emailInput;
    private EditText passwordInput;
    private TextInputLayout emailLayout;
    private TextInputLayout passwordLayout;
    private Button loginButton;
    private TextView messageView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loginUseCase = new LoginUseCase(authRepository);

        if (getCurrentAuthenticatedUser() != null) {
            navigateToHomeClearingTask();
            return;
        }

        setContentView(R.layout.activity_login);

        emailInput = findViewById(R.id.loginEmail);
        passwordInput = findViewById(R.id.loginPassword);
        emailLayout = findViewById(R.id.loginEmailLayout);
        passwordLayout = findViewById(R.id.loginPasswordLayout);
        loginButton = findViewById(R.id.loginButton);
        messageView = findViewById(R.id.loginMessage);

        SimpleTextWatcher watcher = text -> updateValidation(formState.isSubmitAttempted());
        emailInput.addTextChangedListener(watcher);
        passwordInput.addTextChangedListener(watcher);
        updateValidation(formState.isSubmitAttempted());

        loginButton.setOnClickListener(view -> login());
        findViewById(R.id.createAccountLink).setOnClickListener(view ->
                startActivity(new Intent(this, RegisterActivity.class)));
    }

    private void login() {
        LoginCredentials credentials = readCredentials();
        LoginValidationResult validation = loginUseCase.validate(credentials);
        formState = formState.afterValidation(validation);
        renderValidation();
        if (!validation.isValid()) {
            return;
        }

        setLoading(true);
        loginUseCase.execute(credentials, new ResultCallback<AuthenticatedUser>() {
            @Override
            public void onSuccess(AuthenticatedUser result) {
                setLoading(false);
                navigateToHomeClearingTask();
            }

            @Override
            public void onError(Exception error) {
                setLoading(false);
                String errorMessage = LoginUseCase.resolveErrorMessage(error);
                showMessage(errorMessage);
                showLongToast(errorMessage);
            }
        });
    }

    private LoginCredentials readCredentials() {
        return new LoginCredentials(
                emailInput.getText().toString(),
                passwordInput.getText().toString()
        );
    }

    private void updateValidation(boolean showErrors) {
        LoginValidationResult validation = loginUseCase.validate(readCredentials());
        if (showErrors) {
            formState = formState.afterValidation(validation);
            renderValidation();
        } else {
            clearValidation();
        }
        loginButton.setEnabled(validation.isValid());
    }

    private void renderValidation() {
        LoginValidationResult validation = formState.getValidation();
        emailLayout.setError(validation.getEmailError());
        passwordLayout.setError(validation.getPasswordError());
    }

    private void clearValidation() {
        emailLayout.setError(null);
        passwordLayout.setError(null);
    }

    private void setLoading(boolean loading) {
        loginButton.setEnabled(!loading && loginUseCase.validate(readCredentials()).isValid());
        loginButton.setText(loading ? R.string.login_submitting : R.string.login_button);
    }

    private void showMessage(String text) {
        messageView.setText(text);
        messageView.setVisibility(VISIBLE);
    }
}

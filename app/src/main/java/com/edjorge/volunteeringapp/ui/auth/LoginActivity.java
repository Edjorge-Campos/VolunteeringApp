package com.edjorge.volunteeringapp.ui.auth;

import static android.view.View.VISIBLE;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.domain.LoginFormState;
import com.edjorge.volunteeringapp.domain.LoginUseCase;
import com.edjorge.volunteeringapp.domain.LoginValidationResult;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.LoginCredentials;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.ui.base.BaseActivity;
import com.edjorge.volunteeringapp.ui.common.SimpleTextWatcher;
import com.google.android.material.textfield.TextInputLayout;

public class LoginActivity extends BaseActivity {

    private LoginUseCase loginUseCase;
    private LoginFormState formState = LoginFormState.initial();

    private EditText emailInput;
    private EditText passwordInput;
    private TextInputLayout emailLayout;
    private TextInputLayout passwordLayout;
    private Button loginButton;
    private View createAccountButton;
    private TextView messageView;

    @Override
    protected boolean requiresAuthentication() {
        return false;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        loginUseCase = new LoginUseCase(authRepository);

        setContentView(R.layout.activity_login);

        emailInput = findViewById(R.id.loginEmail);
        passwordInput = findViewById(R.id.loginPassword);
        emailLayout = findViewById(R.id.loginEmailLayout);
        passwordLayout = findViewById(R.id.loginPasswordLayout);
        loginButton = findViewById(R.id.loginButton);
        messageView = findViewById(R.id.loginMessage);

        createAccountButton = findViewById(R.id.createAccountLink);
        if (createAccountButton != null) {
            createAccountButton.setVisibility(VISIBLE);
            createAccountButton.setOnClickListener(view ->
                    startActivity(new Intent(this, RegisterActivity.class)));
        }

        SimpleTextWatcher watcher = text -> updateValidation(formState.isSubmitAttempted());
        emailInput.addTextChangedListener(watcher);
        passwordInput.addTextChangedListener(watcher);
        updateValidation(formState.isSubmitAttempted());

        loginButton.setOnClickListener(view -> login());

        View forgotPasswordLink = findViewById(R.id.forgotPasswordLink);
        if (forgotPasswordLink != null) {
            forgotPasswordLink.setOnClickListener(view -> openPasswordResetDialog());
        }

        if (getCurrentAuthenticatedUser() != null) {
            verifyExistingAdminSession();
        }
    }

    private void verifyExistingAdminSession() {
        setLoading(true);
        authRepository.verifyAuthenticatedSession(new ResultCallback<AuthenticatedUser>() {
            @Override
            public void onSuccess(AuthenticatedUser user) {
                navigateToHomeClearingTask();
            }

            @Override
            public void onError(Exception error) {
                setLoading(false);
                String errorMessage = LoginUseCase.resolveErrorMessage(error);
                showMessage(errorMessage);
            }
        });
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
                passwordInput.setText("");
                navigateToHomeClearingTask();
            }

            @Override
            public void onError(Exception error) {
                setLoading(false);
                passwordInput.setText("");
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
        if (createAccountButton != null) {
            createAccountButton.setEnabled(!loading);
        }
    }

    private void openPasswordResetDialog() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        input.setHint(R.string.register_email_label);
        String prefilled = emailInput.getText() == null ? "" : emailInput.getText().toString().trim();
        input.setText(prefilled);
        int pad = Math.round(20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad / 2, pad, pad / 2);

        new AlertDialog.Builder(this)
                .setTitle(R.string.login_reset_title)
                .setMessage(R.string.login_reset_message)
                .setView(input)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.login_reset_send, (dialog, which) -> {
                    String email = input.getText() == null ? "" : input.getText().toString().trim();
                    authRepository.sendPasswordResetEmail(email, new ResultCallback<Void>() {
                        @Override
                        public void onSuccess(Void result) {
                            showLongToast(R.string.login_reset_sent);
                        }

                        @Override
                        public void onError(Exception error) {
                            showLongToast(error != null && error.getMessage() != null
                                    ? error.getMessage()
                                    : "Não foi possível enviar o email de recuperação.");
                        }
                    });
                })
                .show();
    }

    private void showMessage(String text) {
        messageView.setText(text);
        messageView.setVisibility(VISIBLE);
    }
}

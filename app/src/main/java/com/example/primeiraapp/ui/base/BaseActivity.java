package com.example.primeiraapp.ui.base;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.ColorRes;
import androidx.annotation.IdRes;
import androidx.annotation.LayoutRes;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.example.primeiraapp.R;
import com.example.primeiraapp.model.AuthenticatedUser;
import com.example.primeiraapp.model.WeeklyAvailability;
import com.example.primeiraapp.repository.AuthRepository;
import com.example.primeiraapp.repository.ResultCallback;
import com.example.primeiraapp.repository.firebase.FirebaseAuthRepository;
import com.example.primeiraapp.ui.auth.LoginActivity;
import com.example.primeiraapp.ui.common.SystemBarInsetsHelper;
import com.example.primeiraapp.ui.home.HomePage;
import com.example.primeiraapp.util.AppLogger;

/**
 * Classe base abstrata rasa para todas as Activities da aplicação.
 * Impõe guarda centralizada de sessão de administrador em todos os ecrãs internos,
 * além de gerir insets do sistema, feedback seguro e navegação.
 */
public abstract class BaseActivity extends AppCompatActivity {

    protected final AuthRepository authRepository = new FirebaseAuthRepository();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean isDebuggable = (getApplicationInfo().flags & ApplicationInfo.FLAG_DEBUGGABLE) != 0;
        AppLogger.setDebugLoggingEnabled(isDebuggable);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (requiresAuthentication()) {
            enforceAdminSession();
        }
    }

    protected boolean requiresAuthentication() {
        return true;
    }

    protected boolean requiresAdminAuthorization() {
        return false;
    }

    private void enforceAdminSession() {
        if (getCurrentAuthenticatedUser() == null) {
            navigateToLoginClearingTask();
            return;
        }
        ResultCallback<AuthenticatedUser> callback = new ResultCallback<AuthenticatedUser>() {
            @Override
            public void onSuccess(AuthenticatedUser user) {
                // A sessão foi validada com o nível de acesso requerido pelo ecrã.
            }

            @Override
            public void onError(Exception error) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (getCurrentAuthenticatedUser() == null) {
                    showLongToast(error != null && error.getMessage() != null
                            ? error.getMessage()
                            : "A sessão expirou. Inicia sessão novamente.");
                    navigateToLoginClearingTask();
                    return;
                }
                if (requiresAdminAuthorization()
                        && error != null
                        && FirebaseAuthRepository.ADMIN_ONLY_ACCESS_MESSAGE.equals(error.getMessage())) {
                    showShortToast(error.getMessage());
                    finish();
                    return;
                }
                showLongToast(error != null && error.getMessage() != null
                        ? error.getMessage()
                        : "Não foi possível validar a sessão.");
                navigateToLoginClearingTask();
            }
        };
        if (requiresAdminAuthorization()) {
            authRepository.verifyAdminSession(callback);
        } else {
            authRepository.verifyAuthenticatedSession(callback);
        }
    }

    @Override
    public void setContentView(@LayoutRes int layoutResID) {
        super.setContentView(layoutResID);
        SystemBarInsetsHelper.apply(this);
    }

    @Nullable
    protected AuthenticatedUser getCurrentAuthenticatedUser() {
        return authRepository.getCurrentUser();
    }

    protected void bindBackButton(@IdRes int buttonId) {
        View backButton = findViewById(buttonId);
        if (backButton != null) {
            backButton.setOnClickListener(v -> finish());
        }
    }

    protected void showShortToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }

    protected void showShortToast(@StringRes int messageRes) {
        Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show();
    }

    protected void showLongToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    protected void showLongToast(@StringRes int messageRes) {
        Toast.makeText(this, messageRes, Toast.LENGTH_LONG).show();
    }

    protected int getColorCompat(@ColorRes int colorRes) {
        return ContextCompat.getColor(this, colorRes);
    }

    protected void navigateToHomeClearingTask() {
        Intent intent = new Intent(this, HomePage.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    protected void navigateToLoginClearingTask() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    protected void renderAvailabilityBadge(
            @Nullable TextView badgeView,
            @Nullable WeeklyAvailability availability,
            String undefinedFallback
    ) {
        if (badgeView == null) {
            return;
        }
        if (availability == null || !availability.isDefined()) {
            badgeView.setText(undefinedFallback);
            badgeView.setBackgroundResource(R.drawable.bg_badge_neutral);
            badgeView.setTextColor(getColorCompat(R.color.text_secondary));
            return;
        }
        badgeView.setText(availability.formatBadgeSummary(undefinedFallback));
        badgeView.setBackgroundResource(R.drawable.bg_badge_subscribed);
        badgeView.setTextColor(getColorCompat(R.color.status_subscribed_text));
    }
}

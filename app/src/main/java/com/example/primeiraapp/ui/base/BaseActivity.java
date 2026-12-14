package com.example.primeiraapp.ui.base;

import android.content.Intent;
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
import com.example.primeiraapp.repository.firebase.FirebaseAuthRepository;
import com.example.primeiraapp.ui.auth.LoginActivity;
import com.example.primeiraapp.ui.common.SystemBarInsetsHelper;
import com.example.primeiraapp.ui.home.HomePage;

/**
 * Classe base abstrata rasa para todas as Activities da aplicação.
 * Elimina repetição de configuração de margens do sistema (edge-to-edge),
 * botões de retorno, feedback visual (Toasts), badges comuns e navegação de sessão.
 */
public abstract class BaseActivity extends AppCompatActivity {

    protected final AuthRepository authRepository = new FirebaseAuthRepository();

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

package com.example.primeiraapp.ui.birthday;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.example.primeiraapp.R;
import com.example.primeiraapp.model.Birthday;
import com.example.primeiraapp.model.enums.BirthdayStatus;
import com.example.primeiraapp.util.DimensionUtils;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

/**
 * Componente responsável pela construção visual dos cartões de aniversário,
 * isolando o código de UI programático da lógica do ecrã {@link BirthdaysPage}.
 */
public final class BirthdayCardBinder {

    public interface BirthdayActionListener {
        void onToggleStatusRequested(Birthday birthday, Button actionButton);

        void onDeleteRequested(Birthday birthday);
    }

    private final Context context;

    public BirthdayCardBinder(Context context) {
        this.context = context;
    }

    public MaterialCardView createCard(
            Birthday birthday,
            boolean canManage,
            BirthdayActionListener actionListener
    ) {
        MaterialCardView card = new MaterialCardView(context);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        cardParams.setMargins(0, 0, 0, dp(12));
        card.setLayoutParams(cardParams);
        card.setRadius(dp(16));
        card.setCardElevation(0f);
        card.setCardBackgroundColor(color(R.color.surface));
        card.setStrokeWidth(dp(1));
        card.setStrokeColor(color(R.color.card_stroke));

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(16);
        content.setPadding(pad, pad, pad, pad);

        content.addView(createHeaderRow(birthday));

        if (canManage) {
            content.addView(createDivider());
            content.addView(createActionsRow(birthday, actionListener));
        }

        card.addView(content);
        return card;
    }

    private LinearLayout createHeaderRow(Birthday birthday) {
        LinearLayout headerRow = new LinearLayout(context);
        headerRow.setOrientation(LinearLayout.HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout iconBox = new FrameLayout(context);
        iconBox.setLayoutParams(new LinearLayout.LayoutParams(dp(44), dp(44)));
        iconBox.setBackgroundResource(R.drawable.bg_icon_badge_amber);

        ImageView icon = new ImageView(context);
        icon.setLayoutParams(new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        icon.setImageResource(R.drawable.ic_cake);
        icon.setImageTintList(ColorStateList.valueOf(color(R.color.secondary)));
        iconBox.addView(icon);

        LinearLayout textCol = new LinearLayout(context);
        textCol.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams textColParams = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
        );
        textColParams.setMargins(dp(14), 0, dp(10), 0);
        textCol.setLayoutParams(textColParams);

        TextView title = new TextView(context);
        title.setText(birthday.getNome());
        title.setTextColor(color(R.color.text_primary));
        title.setTextSize(16f);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        textCol.addView(title);

        TextView details = new TextView(context);
        details.setText(birthday.getFormattedDate() + " · " + birthday.getDisplayContact());
        details.setTextColor(color(R.color.text_secondary));
        details.setTextSize(13f);
        details.setPadding(0, dp(2), 0, 0);
        textCol.addView(details);

        BirthdayStatus status = birthday.getStatus();
        TextView statusBadge = new TextView(context);
        statusBadge.setText(status.getBadgeLabel());
        statusBadge.setTextSize(11f);
        statusBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        statusBadge.setPadding(dp(10), dp(5), dp(10), dp(5));
        if (status.isActive()) {
            statusBadge.setBackgroundResource(R.drawable.bg_badge_subscribed);
            statusBadge.setTextColor(color(R.color.status_subscribed_text));
        } else {
            statusBadge.setBackgroundResource(R.drawable.bg_badge_warning);
            statusBadge.setTextColor(color(R.color.status_warning_text));
        }

        headerRow.addView(iconBox);
        headerRow.addView(textCol);
        headerRow.addView(statusBadge);
        return headerRow;
    }

    private View createDivider() {
        View divider = new View(context);
        LinearLayout.LayoutParams divParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)
        );
        divParams.setMargins(0, dp(14), 0, dp(12));
        divider.setLayoutParams(divParams);
        divider.setBackgroundColor(color(R.color.divider));
        return divider;
    }

    private LinearLayout createActionsRow(Birthday birthday, BirthdayActionListener actionListener) {
        LinearLayout actions = new LinearLayout(context);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setGravity(Gravity.END);

        MaterialButton toggleButton = new MaterialButton(
                context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle
        );
        LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(0, dp(42), 1f);
        toggleParams.setMargins(0, 0, dp(8), 0);
        toggleButton.setLayoutParams(toggleParams);
        toggleButton.setText(birthday.getStatus().getToggleActionLabel());
        toggleButton.setAllCaps(false);
        toggleButton.setTextSize(13f);
        toggleButton.setInsetTop(0);
        toggleButton.setInsetBottom(0);
        toggleButton.setCornerRadius(dp(10));
        toggleButton.setBackgroundTintList(ColorStateList.valueOf(color(R.color.surface_subtle)));
        toggleButton.setStrokeColor(ColorStateList.valueOf(color(R.color.input_stroke)));
        toggleButton.setStrokeWidth(dp(1));
        toggleButton.setTextColor(color(R.color.text_primary));
        toggleButton.setOnClickListener(v -> actionListener.onToggleStatusRequested(birthday, toggleButton));

        MaterialButton deleteButton = new MaterialButton(
                context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle
        );
        deleteButton.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(42)
        ));
        deleteButton.setText("Remover");
        deleteButton.setAllCaps(false);
        deleteButton.setTextSize(13f);
        deleteButton.setInsetTop(0);
        deleteButton.setInsetBottom(0);
        deleteButton.setCornerRadius(dp(10));
        deleteButton.setBackgroundTintList(ColorStateList.valueOf(color(R.color.error_container)));
        deleteButton.setStrokeColor(ColorStateList.valueOf(color(R.color.error_stroke)));
        deleteButton.setStrokeWidth(dp(1));
        deleteButton.setTextColor(color(R.color.on_error_container));
        deleteButton.setOnClickListener(v -> actionListener.onDeleteRequested(birthday));

        actions.addView(toggleButton);
        actions.addView(deleteButton);
        return actions;
    }

    private int color(int colorRes) {
        return ContextCompat.getColor(context, colorRes);
    }

    private int dp(int value) {
        return DimensionUtils.dpToPx(context, value);
    }
}

package com.example.primeiraapp.ui.schedule;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.example.primeiraapp.R;
import com.example.primeiraapp.model.Shift;
import com.example.primeiraapp.model.enums.ShiftEnrollmentState;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Componente dedicado à criação e preenchimento visual dos cartões de turno ({@code item_shift_card.xml}),
 * separando a apresentação de itens da orquestração do ecrã {@link SchedulePage}.
 */
public final class ShiftCardBinder {

    public interface ShiftActionListener {
        void onSignUpRequested(Shift shift, Button actionButton);

        void onCancelSignUpRequested(Shift shift, Button actionButton);
    }

    private final Context context;
    private final LayoutInflater inflater;

    public ShiftCardBinder(Context context) {
        this.context = context;
        this.inflater = LayoutInflater.from(context);
    }

    public List<Shift> bindList(
            LinearLayout container,
            List<Shift> shifts,
            @Nullable String currentUserId,
            Set<String> subscribedShiftIds,
            ShiftActionListener actionListener
    ) {
        container.removeAllViews();
        if (shifts == null || shifts.isEmpty()) {
            return Collections.emptyList();
        }

        List<Shift> orderedShifts = new ArrayList<>(shifts);
        Collections.sort(orderedShifts);

        for (Shift shift : orderedShifts) {
            boolean isSubscribed = currentUserId != null
                    && subscribedShiftIds != null
                    && subscribedShiftIds.contains(shift.getId());
            View cardView = createShiftCard(container, shift, currentUserId, isSubscribed, actionListener);
            container.addView(cardView);
        }
        return orderedShifts;
    }

    private View createShiftCard(
            LinearLayout parent,
            Shift shift,
            @Nullable String currentUserId,
            boolean isSubscribed,
            ShiftActionListener actionListener
    ) {
        View cardView = inflater.inflate(R.layout.item_shift_card, parent, false);
        MaterialCardView cardRoot = cardView.findViewById(R.id.shiftCardRoot);
        FrameLayout iconContainer = cardView.findViewById(R.id.shiftIconContainer);
        ImageView shiftIcon = cardView.findViewById(R.id.shiftIcon);
        TextView tvShiftTime = cardView.findViewById(R.id.tvShiftTime);
        TextView tvShiftSubtitle = cardView.findViewById(R.id.tvShiftSubtitle);
        TextView tvStatusBadge = cardView.findViewById(R.id.tvShiftStatusBadge);
        Button primaryButton = cardView.findViewById(R.id.btnShiftPrimary);
        Button cancelButton = cardView.findViewById(R.id.btnShiftCancel);

        tvShiftTime.setText("Início às " + shift.getFormattedStartTime());
        tvShiftSubtitle.setText("Turno semanal · " + shift.getWeekdayDisplayName());

        ShiftEnrollmentState enrollmentState = shift.resolveEnrollmentState(currentUserId, isSubscribed);
        applyVisualState(enrollmentState, cardRoot, iconContainer, shiftIcon, tvStatusBadge, primaryButton, cancelButton);

        primaryButton.setOnClickListener(v -> actionListener.onSignUpRequested(shift, primaryButton));
        cancelButton.setOnClickListener(v -> actionListener.onCancelSignUpRequested(shift, cancelButton));
        return cardView;
    }

    private void applyVisualState(
            ShiftEnrollmentState state,
            MaterialCardView cardRoot,
            FrameLayout iconContainer,
            ImageView shiftIcon,
            TextView tvStatusBadge,
            Button primaryButton,
            Button cancelButton
    ) {
        tvStatusBadge.setText(state.getBadgeLabel());

        switch (state) {
            case SUBSCRIBED:
                tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_subscribed);
                tvStatusBadge.setTextColor(color(R.color.status_subscribed_text));
                cardRoot.setStrokeColor(color(R.color.status_subscribed_stroke));
                iconContainer.setBackgroundResource(R.drawable.bg_icon_badge_emerald);
                shiftIcon.setImageTintList(ColorStateList.valueOf(color(R.color.primary)));

                primaryButton.setVisibility(View.GONE);
                cancelButton.setText(state.getActionLabel());
                cancelButton.setVisibility(View.VISIBLE);
                break;

            case CLOSED:
                tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_closed);
                tvStatusBadge.setTextColor(color(R.color.on_error_container));
                iconContainer.setBackgroundResource(R.drawable.bg_icon_badge_neutral);
                shiftIcon.setImageTintList(ColorStateList.valueOf(color(R.color.text_secondary)));

                primaryButton.setText(state.getActionLabel());
                primaryButton.setEnabled(false);
                primaryButton.setVisibility(View.VISIBLE);
                cancelButton.setVisibility(View.GONE);
                break;

            case REQUIRES_AUTH:
            case AVAILABLE:
            default:
                tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_available);
                tvStatusBadge.setTextColor(color(R.color.status_available_text));

                primaryButton.setText(state.getActionLabel());
                primaryButton.setEnabled(state.isPrimaryActionEnabled());
                primaryButton.setVisibility(View.VISIBLE);
                cancelButton.setVisibility(View.GONE);
                break;
        }
    }

    private int color(int colorRes) {
        return ContextCompat.getColor(context, colorRes);
    }
}

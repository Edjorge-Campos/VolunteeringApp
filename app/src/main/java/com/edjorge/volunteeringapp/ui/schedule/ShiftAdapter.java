package com.edjorge.volunteeringapp.ui.schedule;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.model.Shift;
import com.edjorge.volunteeringapp.model.enums.ShiftEnrollmentState;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ShiftAdapter extends RecyclerView.Adapter<ShiftAdapter.ViewHolder> {

    public interface ShiftActionListener {
        void onSignUpRequested(Shift shift);

        void onSkipDateRequested(Shift shift);

        void onUndoSkipDateRequested(Shift shift);

        void onCancelSignUpRequested(Shift shift);
    }

    private final ShiftActionListener actionListener;
    private final List<Shift> shifts = new ArrayList<>();
    private Set<String> subscribedShiftIds = Collections.emptySet();
    private Set<String> skippedShiftIds = Collections.emptySet();
    private String selectedDateShortLabel = "";
    @Nullable
    private String currentUserId;
    @Nullable
    private String busyShiftId;
    private ScheduleViewModel.BusyAction busyAction = ScheduleViewModel.BusyAction.NONE;

    public ShiftAdapter(ShiftActionListener actionListener) {
        this.actionListener = actionListener;
    }

    public void submitState(ScheduleViewModel.UiState state) {
        shifts.clear();
        shifts.addAll(state.getShifts());
        subscribedShiftIds = new HashSet<>(state.getSubscribedShiftIds());
        skippedShiftIds = new HashSet<>(state.getSkippedShiftIds());
        selectedDateShortLabel = state.getSelectedDateShortLabel();
        currentUserId = state.getCurrentUserId();
        busyShiftId = state.getBusyShiftId();
        busyAction = state.getBusyAction();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_shift_card, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Shift shift = shifts.get(position);
        boolean isSubscribed = currentUserId != null && subscribedShiftIds.contains(shift.getId());
        boolean isSkipped = isSubscribed && skippedShiftIds.contains(shift.getId());
        boolean isBusy = busyShiftId != null && busyShiftId.equals(shift.getId());
        holder.bind(
                shift,
                currentUserId,
                isSubscribed,
                isSkipped,
                selectedDateShortLabel,
                isBusy,
                busyAction,
                actionListener
        );
    }

    @Override
    public int getItemCount() {
        return shifts.size();
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        private final MaterialCardView cardRoot;
        private final FrameLayout iconContainer;
        private final ImageView shiftIcon;
        private final TextView tvShiftTime;
        private final TextView tvShiftSubtitle;
        private final TextView tvStatusBadge;
        private final Button primaryButton;
        private final Button skipDateButton;
        private final Button cancelButton;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            cardRoot = itemView.findViewById(R.id.shiftCardRoot);
            iconContainer = itemView.findViewById(R.id.shiftIconContainer);
            shiftIcon = itemView.findViewById(R.id.shiftIcon);
            tvShiftTime = itemView.findViewById(R.id.tvShiftTime);
            tvShiftSubtitle = itemView.findViewById(R.id.tvShiftSubtitle);
            tvStatusBadge = itemView.findViewById(R.id.tvShiftStatusBadge);
            primaryButton = itemView.findViewById(R.id.btnShiftPrimary);
            skipDateButton = itemView.findViewById(R.id.btnShiftSkipDate);
            cancelButton = itemView.findViewById(R.id.btnShiftCancel);
        }

        void bind(
                Shift shift,
                @Nullable String currentUserId,
                boolean isSubscribed,
                boolean isSkipped,
                String dateShort,
                boolean isBusy,
                ScheduleViewModel.BusyAction busyAction,
                ShiftActionListener listener
        ) {
            Context context = itemView.getContext();
            tvShiftTime.setText("Início às " + shift.getFormattedStartTime());
            tvShiftSubtitle.setText("Turno semanal · " + shift.getWeekdayDisplayName());

            ShiftEnrollmentState state = shift.resolveEnrollmentState(currentUserId, isSubscribed, isSkipped);
            tvStatusBadge.setText(state.getBadgeLabel());

            switch (state) {
                case SUBSCRIBED:
                    tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_subscribed);
                    tvStatusBadge.setTextColor(color(context, R.color.status_subscribed_text));
                    cardRoot.setStrokeColor(color(context, R.color.status_subscribed_stroke));
                    iconContainer.setBackgroundResource(R.drawable.bg_icon_badge_emerald);
                    shiftIcon.setImageTintList(ColorStateList.valueOf(color(context, R.color.primary)));

                    primaryButton.setVisibility(View.GONE);
                    primaryButton.setOnClickListener(null);

                    skipDateButton.setText(isBusy && busyAction == ScheduleViewModel.BusyAction.SKIPPING_DATE
                            ? "A marcar ausência…"
                            : "Faltar só neste dia (" + dateShort + ")");
                    skipDateButton.setEnabled(!isBusy);
                    skipDateButton.setVisibility(View.VISIBLE);
                    skipDateButton.setOnClickListener(v -> listener.onSkipDateRequested(shift));

                    cancelButton.setText(isBusy && busyAction == ScheduleViewModel.BusyAction.CANCELLING_ALL
                            ? "A cancelar…"
                            : state.getActionLabel());
                    cancelButton.setEnabled(!isBusy);
                    cancelButton.setVisibility(View.VISIBLE);
                    cancelButton.setOnClickListener(v -> listener.onCancelSignUpRequested(shift));
                    break;

                case SKIPPED_DATE:
                    tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_warning);
                    tvStatusBadge.setTextColor(color(context, R.color.status_warning_text));
                    cardRoot.setStrokeColor(color(context, R.color.secondary_container_stroke));
                    iconContainer.setBackgroundResource(R.drawable.bg_icon_badge_amber);
                    shiftIcon.setImageTintList(ColorStateList.valueOf(color(context, R.color.secondary)));

                    primaryButton.setText(isBusy && busyAction == ScheduleViewModel.BusyAction.RESTORING_DATE
                            ? "A repor participação…"
                            : "Voltar a participar (" + dateShort + ")");
                    primaryButton.setEnabled(!isBusy);
                    primaryButton.setVisibility(View.VISIBLE);
                    primaryButton.setOnClickListener(v -> listener.onUndoSkipDateRequested(shift));

                    skipDateButton.setVisibility(View.GONE);
                    skipDateButton.setOnClickListener(null);

                    cancelButton.setText(isBusy && busyAction == ScheduleViewModel.BusyAction.CANCELLING_ALL
                            ? "A cancelar…"
                            : "Cancelar todas as semanas");
                    cancelButton.setEnabled(!isBusy);
                    cancelButton.setVisibility(View.VISIBLE);
                    cancelButton.setOnClickListener(v -> listener.onCancelSignUpRequested(shift));
                    break;

                case CLOSED:
                    tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_closed);
                    tvStatusBadge.setTextColor(color(context, R.color.on_error_container));
                    cardRoot.setStrokeColor(color(context, R.color.card_stroke));
                    iconContainer.setBackgroundResource(R.drawable.bg_icon_badge_neutral);
                    shiftIcon.setImageTintList(ColorStateList.valueOf(color(context, R.color.text_secondary)));

                    primaryButton.setText(state.getActionLabel());
                    primaryButton.setEnabled(false);
                    primaryButton.setVisibility(View.VISIBLE);
                    primaryButton.setOnClickListener(null);
                    skipDateButton.setVisibility(View.GONE);
                    skipDateButton.setOnClickListener(null);
                    cancelButton.setVisibility(View.GONE);
                    cancelButton.setOnClickListener(null);
                    break;

                case REQUIRES_AUTH:
                case AVAILABLE:
                default:
                    tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_available);
                    tvStatusBadge.setTextColor(color(context, R.color.status_available_text));
                    cardRoot.setStrokeColor(color(context, R.color.card_stroke));
                    iconContainer.setBackgroundResource(R.drawable.bg_icon_badge_emerald);
                    shiftIcon.setImageTintList(ColorStateList.valueOf(color(context, R.color.primary)));

                    primaryButton.setText(isBusy && busyAction == ScheduleViewModel.BusyAction.SIGNING_UP
                            ? "A preparar inscrição semanal…"
                            : state.getActionLabel());
                    primaryButton.setEnabled(!isBusy && state.isPrimaryActionEnabled());
                    primaryButton.setVisibility(View.VISIBLE);
                    primaryButton.setOnClickListener(v -> listener.onSignUpRequested(shift));
                    skipDateButton.setVisibility(View.GONE);
                    skipDateButton.setOnClickListener(null);
                    cancelButton.setVisibility(View.GONE);
                    cancelButton.setOnClickListener(null);
                    break;
            }
        }

        private int color(Context context, int colorRes) {
            return ContextCompat.getColor(context, colorRes);
        }
    }
}

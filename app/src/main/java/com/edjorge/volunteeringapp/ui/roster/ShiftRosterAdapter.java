package com.edjorge.volunteeringapp.ui.roster;

import android.content.Context;
import android.content.res.Resources;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.domain.ShiftReminderCalculator;
import com.edjorge.volunteeringapp.model.Shift;
import com.edjorge.volunteeringapp.model.ShiftSignup;
import com.edjorge.volunteeringapp.model.enums.ShiftStatus;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

public final class ShiftRosterAdapter extends RecyclerView.Adapter<ShiftRosterAdapter.ViewHolder> {

    public interface ShiftManageListener {
        void onChangeStatusRequested(Shift shift);

        void onDeleteShiftRequested(Shift shift);
    }

    private final ShiftManageListener manageListener;
    private final List<ShiftRosterViewModel.RosterItem> items = new ArrayList<>();

    public ShiftRosterAdapter(ShiftManageListener manageListener) {
        this.manageListener = manageListener;
    }

    public void submitList(List<ShiftRosterViewModel.RosterItem> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_shift_roster, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position), manageListener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        private final TextView shiftTime;
        private final TextView shiftStatus;
        private final TextView lowAttendanceWarning;
        private final TextView signupCount;
        private final TextView signupNames;
        private final TextView absentNames;
        private final MaterialButton btnChangeStatus;
        private final MaterialButton btnDeleteShift;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            shiftTime = itemView.findViewById(R.id.rosterShiftTime);
            shiftStatus = itemView.findViewById(R.id.rosterShiftStatus);
            lowAttendanceWarning = itemView.findViewById(R.id.rosterLowAttendanceWarning);
            signupCount = itemView.findViewById(R.id.rosterSignupCount);
            signupNames = itemView.findViewById(R.id.rosterSignupNames);
            absentNames = itemView.findViewById(R.id.rosterAbsentNames);
            btnChangeStatus = itemView.findViewById(R.id.btnManageShiftStatus);
            btnDeleteShift = itemView.findViewById(R.id.btnDeleteShift);
        }

        void bind(ShiftRosterViewModel.RosterItem item, ShiftManageListener listener) {
            Context context = itemView.getContext();
            Resources res = itemView.getResources();
            Shift shift = item.getShift();

            shiftTime.setText(shift.getFormattedStartTime() + " · " + shift.getWeekdayDisplayName());
            bindStatusBadge(context, shift.getShiftStatus());

            btnChangeStatus.setOnClickListener(v -> listener.onChangeStatusRequested(shift));
            btnDeleteShift.setOnClickListener(v -> listener.onDeleteShiftRequested(shift));

            if (item.isLoadingSignups()) {
                lowAttendanceWarning.setVisibility(View.GONE);
                absentNames.setVisibility(View.GONE);
                signupCount.setText(R.string.roster_loading_signups);
                signupNames.setText("");
                return;
            }

            if (item.getErrorMessage() != null) {
                lowAttendanceWarning.setVisibility(View.GONE);
                absentNames.setVisibility(View.GONE);
                signupCount.setText(item.getErrorMessage());
                signupNames.setText("");
                return;
            }

            List<ShiftSignup> confirmed = item.getConfirmedSignups();
            List<ShiftSignup> absent = item.getAbsentSignups();

            if (shift.isOpen() && confirmed.size() < ShiftReminderCalculator.MIN_VOLUNTEERS_PER_SHIFT) {
                lowAttendanceWarning.setText(
                        "Poucos voluntários: apenas " + confirmed.size() + " confirmado(s) neste dia (mínimo recomendado: "
                                + ShiftReminderCalculator.MIN_VOLUNTEERS_PER_SHIFT + ")."
                );
                lowAttendanceWarning.setVisibility(View.VISIBLE);
            } else {
                lowAttendanceWarning.setVisibility(View.GONE);
            }

            if (confirmed.isEmpty()) {
                signupCount.setText("Sem voluntários confirmados neste dia.");
                signupNames.setText("");
            } else {
                signupCount.setText(res.getQuantityString(
                        R.plurals.roster_signup_count,
                        confirmed.size(),
                        confirmed.size()
                ));
                signupNames.setText(formatNames(confirmed, res));
            }

            if (absent.isEmpty()) {
                absentNames.setVisibility(View.GONE);
            } else {
                absentNames.setText("Ausentes só neste dia:\n" + formatNames(absent, res));
                absentNames.setVisibility(View.VISIBLE);
            }
        }

        private void bindStatusBadge(Context context, ShiftStatus status) {
            switch (status) {
                case OPEN:
                    shiftStatus.setText("Aberto");
                    shiftStatus.setBackgroundResource(R.drawable.bg_badge_available);
                    shiftStatus.setTextColor(ContextCompat.getColor(context, R.color.status_available_text));
                    break;
                case CANCELLED:
                    shiftStatus.setText("Cancelado");
                    shiftStatus.setBackgroundResource(R.drawable.bg_badge_closed);
                    shiftStatus.setTextColor(ContextCompat.getColor(context, R.color.on_error_container));
                    break;
                case CLOSED:
                default:
                    shiftStatus.setText("Fechado");
                    shiftStatus.setBackgroundResource(R.drawable.bg_badge_neutral);
                    shiftStatus.setTextColor(ContextCompat.getColor(context, R.color.text_secondary));
                    break;
            }
        }

        private String formatNames(List<ShiftSignup> list, Resources res) {
            StringBuilder names = new StringBuilder();
            for (ShiftSignup signup : list) {
                if (names.length() > 0) {
                    names.append('\n');
                }
                names.append("• ").append(resolveSignupName(signup, res));
            }
            return names.toString();
        }

        private String resolveSignupName(ShiftSignup signup, Resources res) {
            String displayName = signup.getDisplayName();
            if (displayName != null && !displayName.trim().isEmpty()) {
                return displayName.trim();
            }
            String userId = signup.getUserId();
            if (userId == null || userId.trim().isEmpty()) {
                return res.getString(R.string.roster_name_unavailable);
            }
            String normalizedId = userId.trim();
            String suffix = normalizedId.substring(Math.max(0, normalizedId.length() - 4));
            return res.getString(R.string.roster_legacy_signup_name, suffix);
        }
    }
}

package com.edjorge.volunteeringapp.ui.birthday;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.model.Birthday;
import com.edjorge.volunteeringapp.model.enums.BirthdayStatus;
import com.edjorge.volunteeringapp.model.enums.UserRole;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

public final class BirthdayAdapter extends RecyclerView.Adapter<BirthdayAdapter.ViewHolder> {

    public interface BirthdayActionListener {
        void onToggleStatusRequested(Birthday birthday);

        void onDeleteRequested(Birthday birthday);
    }

    private final BirthdayActionListener actionListener;
    private final List<Birthday> birthdays = new ArrayList<>();
    private UserRole currentUserRole = UserRole.VOLUNTEER;
    @Nullable
    private String currentUserId;
    @Nullable
    private String busyBirthdayId;

    public BirthdayAdapter(BirthdayActionListener actionListener) {
        this.actionListener = actionListener;
    }

    public void submitState(BirthdaysViewModel.UiState state, @Nullable String currentUid) {
        birthdays.clear();
        birthdays.addAll(state.getBirthdays());
        currentUserRole = state.getUserRole();
        currentUserId = currentUid;
        busyBirthdayId = state.getBusyBirthdayId();
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_birthday_card, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Birthday birthday = birthdays.get(position);
        boolean canManage = birthday.canBeManagedBy(currentUserId, currentUserRole);
        boolean isBusy = busyBirthdayId != null && busyBirthdayId.equals(birthday.getId());
        holder.bind(birthday, canManage, isBusy, actionListener);
    }

    @Override
    public int getItemCount() {
        return birthdays.size();
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        private final TextView tvName;
        private final TextView tvDetails;
        private final TextView tvStatusBadge;
        private final View divider;
        private final View actionsRow;
        private final MaterialButton toggleButton;
        private final MaterialButton deleteButton;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tvBirthdayName);
            tvDetails = itemView.findViewById(R.id.tvBirthdayDetails);
            tvStatusBadge = itemView.findViewById(R.id.tvBirthdayStatusBadge);
            divider = itemView.findViewById(R.id.birthdayCardDivider);
            actionsRow = itemView.findViewById(R.id.birthdayActionsRow);
            toggleButton = itemView.findViewById(R.id.btnBirthdayToggle);
            deleteButton = itemView.findViewById(R.id.btnBirthdayDelete);
        }

        void bind(
                Birthday birthday,
                boolean canManage,
                boolean isBusy,
                BirthdayActionListener listener
        ) {
            Context context = itemView.getContext();
            tvName.setText(birthday.getNome());
            tvDetails.setText(birthday.getFormattedDate() + " · " + birthday.getDisplayContact());

            BirthdayStatus status = birthday.getStatus();
            tvStatusBadge.setText(status.getBadgeLabel());
            if (status.isActive()) {
                tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_subscribed);
                tvStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.status_subscribed_text));
            } else {
                tvStatusBadge.setBackgroundResource(R.drawable.bg_badge_warning);
                tvStatusBadge.setTextColor(ContextCompat.getColor(context, R.color.status_warning_text));
            }

            if (canManage) {
                divider.setVisibility(View.VISIBLE);
                actionsRow.setVisibility(View.VISIBLE);
                toggleButton.setText(status.getToggleActionLabel());
                toggleButton.setEnabled(!isBusy);
                deleteButton.setEnabled(!isBusy);
                toggleButton.setOnClickListener(v -> listener.onToggleStatusRequested(birthday));
                deleteButton.setOnClickListener(v -> listener.onDeleteRequested(birthday));
            } else {
                divider.setVisibility(View.GONE);
                actionsRow.setVisibility(View.GONE);
                toggleButton.setOnClickListener(null);
                deleteButton.setOnClickListener(null);
            }
        }
    }
}

package com.edjorge.volunteeringapp.ui.roster;

import android.content.res.Resources;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.model.Shift;
import com.edjorge.volunteeringapp.model.ShiftSignup;

import java.util.ArrayList;
import java.util.List;

public final class ShiftRosterAdapter extends RecyclerView.Adapter<ShiftRosterAdapter.ViewHolder> {

    private final List<ShiftRosterViewModel.RosterItem> items = new ArrayList<>();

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
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        private final TextView shiftTime;
        private final TextView shiftStatus;
        private final TextView signupCount;
        private final TextView signupNames;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            shiftTime = itemView.findViewById(R.id.rosterShiftTime);
            shiftStatus = itemView.findViewById(R.id.rosterShiftStatus);
            signupCount = itemView.findViewById(R.id.rosterSignupCount);
            signupNames = itemView.findViewById(R.id.rosterSignupNames);
        }

        void bind(ShiftRosterViewModel.RosterItem item) {
            Resources res = itemView.getResources();
            Shift shift = item.getShift();

            shiftTime.setText(shift.getFormattedStartTime() + " · " + shift.getWeekdayDisplayName());
            shiftStatus.setText(shift.isOpen() ? R.string.roster_shift_open : R.string.roster_shift_closed);

            if (item.isLoadingSignups()) {
                signupCount.setText(R.string.roster_loading_signups);
                signupNames.setText("");
                return;
            }

            if (item.getErrorMessage() != null) {
                signupCount.setText(item.getErrorMessage());
                signupNames.setText("");
                return;
            }

            List<ShiftSignup> signups = item.getSignups();
            if (signups.isEmpty()) {
                signupCount.setText(R.string.roster_no_signups);
                signupNames.setText("");
                return;
            }

            signupCount.setText(res.getQuantityString(
                    R.plurals.roster_signup_count,
                    signups.size(),
                    signups.size()
            ));

            StringBuilder names = new StringBuilder();
            for (ShiftSignup signup : signups) {
                if (names.length() > 0) {
                    names.append('\n');
                }
                names.append("• ").append(resolveSignupName(signup, res));
            }
            signupNames.setText(names);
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

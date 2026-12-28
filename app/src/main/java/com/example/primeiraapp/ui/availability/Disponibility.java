package com.example.primeiraapp.ui.availability;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.example.primeiraapp.R;
import com.example.primeiraapp.model.AuthenticatedUser;
import com.example.primeiraapp.model.Shift;
import com.example.primeiraapp.model.ShiftSignup;
import com.example.primeiraapp.model.enums.Weekday;
import com.example.primeiraapp.model.enums.UserRole;
import com.example.primeiraapp.repository.ResultCallback;
import com.example.primeiraapp.repository.ShiftRepository;
import com.example.primeiraapp.repository.firebase.FirebaseShiftRepository;
import com.example.primeiraapp.repository.firebase.FirestoreErrorMapper;
import com.example.primeiraapp.ui.base.BaseActivity;
import com.example.primeiraapp.util.AppLogger;

import java.util.ArrayList;
import java.util.List;

public class Disponibility extends BaseActivity {

    private static final String TAG = "ShiftRosterPage";

    private final ShiftRepository shiftRepository = new FirebaseShiftRepository();

    private Spinner weekdayPicker;
    private LinearLayout shiftRosterContainer;
    private TextView rosterStatus;
    private Weekday selectedWeekday = Weekday.today();
    private long loadGeneration;
    private boolean reloadOnStart;
    private boolean rosterAuthorizationVerified;

    @Override
    protected boolean requiresAdminAuthorization() {
        return true;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_disponibility);
        bindBackButton(R.id.btnBackDisponibility);

        weekdayPicker = findViewById(R.id.weekdayPicker);
        shiftRosterContainer = findViewById(R.id.shiftRosterContainer);
        rosterStatus = findViewById(R.id.rosterStatus);

        List<String> weekdayNames = new ArrayList<>();
        for (Weekday weekday : Weekday.values()) {
            weekdayNames.add(weekday.getDisplayName());
        }
        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                R.layout.item_spinner_selected,
                weekdayNames
        );
        adapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        weekdayPicker.setAdapter(adapter);
        weekdayPicker.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                selectedWeekday = Weekday.values()[position];
                if (rosterAuthorizationVerified) {
                    loadRoster(selectedWeekday);
                }
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                loadGeneration++;
                shiftRosterContainer.removeAllViews();
                rosterStatus.setText(R.string.roster_select_weekday);
            }
        });
        weekdayPicker.setSelection(Weekday.today().ordinal());
        verifyRosterAccess();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (reloadOnStart && rosterAuthorizationVerified) {
            reloadOnStart = false;
            loadRoster(selectedWeekday);
        }
    }

    @Override
    protected void onStop() {
        loadGeneration++;
        reloadOnStart = rosterAuthorizationVerified && !isFinishing();
        super.onStop();
    }

    private void verifyRosterAccess() {
        rosterStatus.setText(R.string.roster_checking_access);
        authRepository.resolveCurrentUserRole(new ResultCallback<UserRole>() {
            @Override
            public void onSuccess(UserRole role) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (role == null || !role.isAdmin()) {
                    showShortToast(R.string.roster_admin_only);
                    finish();
                    return;
                }
                rosterAuthorizationVerified = true;
                loadRoster(selectedWeekday);
            }

            @Override
            public void onError(Exception error) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                AppLogger.e(TAG, "Não foi possível validar acesso à lista de inscritos", error);
                rosterStatus.setText(R.string.roster_load_error);
                showLongToast(FirestoreErrorMapper.toUserMessage(
                        error,
                        getString(R.string.roster_load_error)
                ));
            }
        });
    }

    private void loadRoster(Weekday weekday) {
        long requestGeneration = ++loadGeneration;
        shiftRosterContainer.removeAllViews();
        rosterStatus.setText(R.string.roster_loading);
        rosterStatus.setVisibility(View.VISIBLE);

        shiftRepository.getShiftsByWeekday(weekday, new ResultCallback<List<Shift>>() {
            @Override
            public void onSuccess(List<Shift> shifts) {
                if (!isCurrentLoad(requestGeneration)) {
                    return;
                }
                if (shifts == null || shifts.isEmpty()) {
                    rosterStatus.setText(R.string.roster_empty);
                    return;
                }

                rosterStatus.setText(R.string.roster_weekly_note);
                LayoutInflater inflater = LayoutInflater.from(Disponibility.this);
                for (Shift shift : shifts) {
                    View rosterCard = inflater.inflate(
                            R.layout.item_shift_roster,
                            shiftRosterContainer,
                            false
                    );
                    TextView shiftTime = rosterCard.findViewById(R.id.rosterShiftTime);
                    TextView shiftStatus = rosterCard.findViewById(R.id.rosterShiftStatus);
                    TextView signupCount = rosterCard.findViewById(R.id.rosterSignupCount);
                    TextView signupNames = rosterCard.findViewById(R.id.rosterSignupNames);

                    shiftTime.setText(shift.getFormattedStartTime() + " · " + shift.getWeekdayDisplayName());
                    shiftStatus.setText(shift.isOpen() ? R.string.roster_shift_open : R.string.roster_shift_closed);
                    signupCount.setText(R.string.roster_loading_signups);
                    signupNames.setText("");
                    shiftRosterContainer.addView(rosterCard);

                    loadShiftSignups(shift, signupCount, signupNames, requestGeneration);
                }
            }

            @Override
            public void onError(Exception error) {
                if (!isCurrentLoad(requestGeneration)) {
                    return;
                }
                AppLogger.e(TAG, "Erro ao carregar turnos para a lista de inscritos", error);
                rosterStatus.setText(R.string.roster_load_error);
                showLongToast(FirestoreErrorMapper.toUserMessage(
                        error,
                        getString(R.string.roster_load_error)
                ));
            }
        });
    }

    private void loadShiftSignups(
            Shift shift,
            TextView signupCount,
            TextView signupNames,
            long requestGeneration
    ) {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        shiftRepository.getShiftSignups(
                shift.getId(),
                currentUser != null ? currentUser.getUid() : null,
                new ResultCallback<List<ShiftSignup>>() {
            @Override
            public void onSuccess(List<ShiftSignup> signups) {
                if (!isCurrentLoad(requestGeneration)) {
                    return;
                }
                if (signups == null || signups.isEmpty()) {
                    signupCount.setText(R.string.roster_no_signups);
                    signupNames.setText("");
                    return;
                }

                signupCount.setText(getResources().getQuantityString(
                        R.plurals.roster_signup_count,
                        signups.size(),
                        signups.size()
                ));
                StringBuilder names = new StringBuilder();
                for (ShiftSignup signup : signups) {
                    if (names.length() > 0) {
                        names.append('\n');
                    }
                    names.append("• ").append(resolveSignupName(signup));
                }
                signupNames.setText(names);
            }

            @Override
            public void onError(Exception error) {
                if (!isCurrentLoad(requestGeneration)) {
                    return;
                }
                AppLogger.e(TAG, "Erro ao consultar inscritos do turno " + shift.getId(), error);
                signupCount.setText(FirestoreErrorMapper.toUserMessage(
                        error,
                        getString(R.string.roster_signup_error)
                ));
                signupNames.setText("");
            }
        });
    }

    private String resolveSignupName(ShiftSignup signup) {
        String displayName = signup.getDisplayName();
        if (displayName != null && !displayName.trim().isEmpty()) {
            return displayName.trim();
        }

        String userId = signup.getUserId();
        if (userId == null || userId.trim().isEmpty()) {
            return getString(R.string.roster_name_unavailable);
        }
        String normalizedId = userId.trim();
        String suffix = normalizedId.substring(Math.max(0, normalizedId.length() - 4));
        return getString(R.string.roster_legacy_signup_name, suffix);
    }

    private boolean isCurrentLoad(long requestGeneration) {
        return requestGeneration == loadGeneration && !isFinishing() && !isDestroyed();
    }
}

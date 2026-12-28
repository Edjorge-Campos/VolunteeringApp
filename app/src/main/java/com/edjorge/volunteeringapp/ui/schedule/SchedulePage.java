package com.edjorge.volunteeringapp.ui.schedule;

import android.Manifest;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.Shift;
import com.edjorge.volunteeringapp.notifications.ShiftReminderPreferences;
import com.edjorge.volunteeringapp.notifications.ShiftReminderScheduler;
import com.edjorge.volunteeringapp.ui.base.BaseActivity;
import com.edjorge.volunteeringapp.ui.common.MonthCalendarView;
import com.edjorge.volunteeringapp.util.DateFormatUtils;

public class SchedulePage extends BaseActivity implements ShiftAdapter.ShiftActionListener {

    private ScheduleViewModel viewModel;
    private ShiftAdapter shiftAdapter;
    private MonthCalendarView calendarView;
    private RecyclerView shiftRecyclerView;
    private TextView emptyState;
    private TextView selectedDayHeader;
    private TextView shiftCountBadge;
    private boolean reloadAfterStop;
    private boolean notificationPermissionRequested;
    private ActivityResultLauncher<String> notificationPermissionLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_schedule_page);
        bindBackButton(R.id.btnBackSchedule);

        viewModel = new ViewModelProvider(this).get(ScheduleViewModel.class);
        shiftAdapter = new ShiftAdapter(this);
        notificationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) {
                        ShiftReminderScheduler.rescheduleAll(this);
                    }
                }
        );

        calendarView = findViewById(R.id.scheduleCalendar);
        shiftRecyclerView = findViewById(R.id.shiftRecyclerView);
        emptyState = findViewById(R.id.emptyState);
        selectedDayHeader = findViewById(R.id.selectedDayHeader);
        shiftCountBadge = findViewById(R.id.shiftCountBadge);

        shiftRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        shiftRecyclerView.setNestedScrollingEnabled(false);
        shiftRecyclerView.setAdapter(shiftAdapter);

        calendarView.setSelectedDate(
                viewModel.getSelectedYear(),
                viewModel.getSelectedMonth(),
                viewModel.getSelectedDay()
        );
        updateSelectedDateHeader(
                viewModel.getSelectedYear(),
                viewModel.getSelectedMonth(),
                viewModel.getSelectedDay()
        );

        calendarView.setOnDateChangeListener((view, year, month, dayOfMonth) -> {
            updateSelectedDateHeader(year, month, dayOfMonth);
            viewModel.selectDate(year, month, dayOfMonth, getCurrentAuthenticatedUser());
        });

        viewModel.getUiState().observe(this, this::renderShiftsState);
        viewModel.getCalendarIndicators().observe(this, indicators -> {
            if (calendarView != null && indicators != null) {
                calendarView.setShiftIndicators(
                        indicators.getOpenWeekdays(),
                        indicators.getSubscribedWeekdays()
                );
                if (indicators.isSyncedWithUser()) {
                    ShiftReminderScheduler.syncSubscribedShifts(
                            this,
                            indicators.getAllOpenShifts(),
                            indicators.getSubscribedShiftIds()
                    );
                }
            }
        });
        viewModel.getToastEvent().observe(this, event -> {
            if (event == null) {
                return;
            }
            if (event.isLongDuration()) {
                showLongToast(event.getMessage());
            } else {
                showShortToast(event.getMessage());
            }
            viewModel.consumeToastEvent();
        });
        viewModel.getSkipReminderSyncEvent().observe(this, event -> {
            if (event == null) {
                return;
            }
            if (event.isSkipped()) {
                ShiftReminderPreferences.markShiftDateSkipped(this, event.getIsoDate(), event.getShiftId());
            } else {
                ShiftReminderPreferences.unmarkShiftDateSkipped(this, event.getIsoDate(), event.getShiftId());
            }
            viewModel.consumeSkipReminderSyncEvent();
        });

        viewModel.initialize(getCurrentAuthenticatedUser());
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (reloadAfterStop) {
            reloadAfterStop = false;
            viewModel.refresh(getCurrentAuthenticatedUser());
        }
    }

    @Override
    protected void onStop() {
        reloadAfterStop = !isChangingConfigurations() && !isFinishing();
        super.onStop();
    }

    private void updateSelectedDateHeader(int year, int month, int dayOfMonth) {
        if (selectedDayHeader != null) {
            selectedDayHeader.setText(
                    "Turnos · " + DateFormatUtils.formatSelectedDayHeader(year, month, dayOfMonth)
            );
        }
    }

    private void renderShiftsState(ScheduleViewModel.UiState state) {
        shiftAdapter.submitState(state);

        if (state.isLoading()) {
            shiftRecyclerView.setVisibility(View.GONE);
            if (shiftCountBadge != null) {
                shiftCountBadge.setVisibility(View.GONE);
            }
            emptyState.setText(R.string.schedule_loading);
            emptyState.setVisibility(View.VISIBLE);
            return;
        }

        if (state.getStatusErrorMessage() != null) {
            shiftRecyclerView.setVisibility(View.GONE);
            if (shiftCountBadge != null) {
                shiftCountBadge.setVisibility(View.GONE);
            }
            emptyState.setText(state.getStatusErrorMessage());
            emptyState.setVisibility(View.VISIBLE);
            return;
        }

        int total = state.getShifts().size();
        if (total == 0) {
            shiftRecyclerView.setVisibility(View.GONE);
            if (shiftCountBadge != null) {
                shiftCountBadge.setVisibility(View.GONE);
            }
            emptyState.setText(R.string.schedule_empty);
            emptyState.setVisibility(View.VISIBLE);
            return;
        }

        emptyState.setVisibility(View.GONE);
        shiftRecyclerView.setVisibility(View.VISIBLE);
        if (shiftCountBadge != null) {
            shiftCountBadge.setText(total == 1 ? "1 turno" : total + " turnos");
            shiftCountBadge.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onSignUpRequested(Shift shift) {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null) {
            showShortToast("Precisa de iniciar sessão para se inscrever.");
            navigateToLoginClearingTask();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !notificationPermissionRequested
                && ShiftReminderPreferences.isEnabled(this)
                && !ShiftReminderScheduler.hasNotificationPermission(this)) {
            notificationPermissionRequested = true;
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
        viewModel.signUp(shift, currentUser);
    }

    @Override
    public void onSkipDateRequested(Shift shift) {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null) {
            showShortToast("Precisa de iniciar sessão para marcar ausência.");
            navigateToLoginClearingTask();
            return;
        }
        viewModel.skipShiftForSelectedDate(shift, currentUser);
    }

    @Override
    public void onUndoSkipDateRequested(Shift shift) {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null) {
            showShortToast("Precisa de iniciar sessão para repor a participação.");
            navigateToLoginClearingTask();
            return;
        }
        viewModel.undoSkipShiftForSelectedDate(shift, currentUser);
    }

    @Override
    public void onCancelSignUpRequested(Shift shift) {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null) {
            showShortToast("Precisa de iniciar sessão para cancelar a inscrição.");
            navigateToLoginClearingTask();
            return;
        }
        viewModel.cancelSignUp(shift, currentUser);
    }
}

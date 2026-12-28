package com.edjorge.volunteeringapp.ui.roster;

import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.model.Shift;
import com.edjorge.volunteeringapp.model.enums.ShiftStatus;
import com.edjorge.volunteeringapp.model.enums.Weekday;
import com.edjorge.volunteeringapp.ui.base.BaseActivity;
import com.edjorge.volunteeringapp.util.DimensionUtils;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class ShiftRosterActivity extends BaseActivity implements ShiftRosterAdapter.ShiftManageListener {

    private ShiftRosterViewModel viewModel;
    private ShiftRosterAdapter adapter;
    private TextView txtSelectedDate;
    private TextView rosterStatus;
    private boolean reloadOnStart;

    @Override
    protected boolean requiresAdminAuthorization() {
        return true;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_shift_roster);
        bindBackButton(R.id.btnBackRoster);

        viewModel = new ViewModelProvider(this).get(ShiftRosterViewModel.class);
        adapter = new ShiftRosterAdapter(this);

        txtSelectedDate = findViewById(R.id.txtRosterSelectedDate);
        rosterStatus = findViewById(R.id.rosterStatus);
        MaterialButton btnCreateShift = findViewById(R.id.btnCreateShift);
        MaterialButton btnPickDate = findViewById(R.id.btnPickRosterDate);

        RecyclerView recyclerView = findViewById(R.id.shiftRosterRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setNestedScrollingEnabled(false);
        recyclerView.setAdapter(adapter);

        txtSelectedDate.setText(viewModel.getFormattedSelectedDate());
        btnPickDate.setOnClickListener(v -> openDatePicker());
        btnCreateShift.setOnClickListener(v -> openCreateShiftDialog());

        viewModel.getUiState().observe(this, this::renderState);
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
        viewModel.initialize();
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (reloadOnStart) {
            reloadOnStart = false;
            viewModel.refresh();
        }
    }

    @Override
    protected void onStop() {
        reloadOnStart = !isChangingConfigurations() && !isFinishing();
        super.onStop();
    }

    private void openDatePicker() {
        new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    viewModel.selectDate(year, month, dayOfMonth);
                    txtSelectedDate.setText(viewModel.getFormattedSelectedDate());
                },
                viewModel.getSelectedYear(),
                viewModel.getSelectedMonth(),
                viewModel.getSelectedDay()
        ).show();
    }

    private void openCreateShiftDialog() {
        int pad = DimensionUtils.dpToPx(this, 20);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(pad, pad / 2, pad, pad / 2);

        TextView weekdayLabel = new TextView(this);
        weekdayLabel.setText("Dia da semana");
        weekdayLabel.setTextColor(getColorCompat(R.color.text_secondary));
        container.addView(weekdayLabel);

        Spinner weekdaySpinner = new Spinner(this);
        List<String> weekdayNames = new ArrayList<>();
        for (Weekday weekday : Weekday.values()) {
            weekdayNames.add(weekday.getDisplayName());
        }
        ArrayAdapter<String> weekdayAdapter = new ArrayAdapter<>(
                this,
                R.layout.item_spinner_selected,
                weekdayNames
        );
        weekdayAdapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        weekdaySpinner.setAdapter(weekdayAdapter);
        weekdaySpinner.setSelection(viewModel.getSelectedWeekday().ordinal());
        container.addView(weekdaySpinner);

        final int[] selectedTime = {8, 0};
        MaterialButton timeButton = new MaterialButton(
                this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle
        );
        LinearLayout.LayoutParams btnParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        btnParams.topMargin = DimensionUtils.dpToPx(this, 12);
        timeButton.setLayoutParams(btnParams);
        timeButton.setText("Hora de início: 08:00");
        timeButton.setOnClickListener(v -> new TimePickerDialog(
                this,
                (picker, hourOfDay, minute) -> {
                    selectedTime[0] = hourOfDay;
                    selectedTime[1] = minute;
                    timeButton.setText(String.format(
                            Locale.ROOT,
                            "Hora de início: %02d:%02d",
                            hourOfDay,
                            minute
                    ));
                },
                selectedTime[0],
                selectedTime[1],
                true
        ).show());
        container.addView(timeButton);

        TextView statusLabel = new TextView(this);
        statusLabel.setText("Estado inicial");
        statusLabel.setTextColor(getColorCompat(R.color.text_secondary));
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        labelParams.topMargin = DimensionUtils.dpToPx(this, 12);
        statusLabel.setLayoutParams(labelParams);
        container.addView(statusLabel);

        Spinner statusSpinner = new Spinner(this);
        String[] statusLabels = {"Aberto", "Fechado"};
        ArrayAdapter<String> statusAdapter = new ArrayAdapter<>(
                this,
                R.layout.item_spinner_selected,
                statusLabels
        );
        statusAdapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        statusSpinner.setAdapter(statusAdapter);
        container.addView(statusSpinner);

        new AlertDialog.Builder(this)
                .setTitle("Novo turno semanal")
                .setView(container)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Criar", (dialog, which) -> {
                    Weekday weekday = Weekday.values()[weekdaySpinner.getSelectedItemPosition()];
                    String startTime = String.format(Locale.ROOT, "%02d:%02d", selectedTime[0], selectedTime[1]);
                    ShiftStatus status = statusSpinner.getSelectedItemPosition() == 0
                            ? ShiftStatus.OPEN
                            : ShiftStatus.CLOSED;
                    viewModel.createShift(weekday, startTime, status);
                })
                .show();
    }

    @Override
    public void onChangeStatusRequested(Shift shift) {
        String[] labels = {"Aberto (aceita inscrições)", "Fechado", "Cancelado"};
        ShiftStatus[] statuses = {ShiftStatus.OPEN, ShiftStatus.CLOSED, ShiftStatus.CANCELLED};
        int checked = 0;
        for (int i = 0; i < statuses.length; i++) {
            if (statuses[i] == shift.getShiftStatus()) {
                checked = i;
                break;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle("Estado do turno · " + shift.getFormattedStartTime())
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    viewModel.updateShiftStatus(shift, statuses[which]);
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    @Override
    public void onDeleteShiftRequested(Shift shift) {
        new AlertDialog.Builder(this)
                .setTitle("Eliminar turno")
                .setMessage("Eliminar o turno de " + shift.getWeekdayDisplayName() + " às "
                        + shift.getFormattedStartTime() + "?")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Eliminar", (dialog, which) -> viewModel.deleteShift(shift))
                .show();
    }

    private void renderState(ShiftRosterViewModel.UiState state) {
        switch (state.getStatus()) {
            case CHECKING_ACCESS:
                rosterStatus.setText(R.string.roster_checking_access);
                adapter.submitList(Collections.emptyList());
                break;

            case ACCESS_DENIED:
                showShortToast(R.string.roster_admin_only);
                finish();
                break;

            case LOADING:
                rosterStatus.setText(R.string.roster_loading);
                adapter.submitList(Collections.emptyList());
                break;

            case EMPTY:
                rosterStatus.setText(R.string.roster_empty);
                adapter.submitList(Collections.emptyList());
                break;

            case READY:
                rosterStatus.setText(R.string.roster_weekly_note);
                adapter.submitList(state.getItems());
                break;

            case ERROR:
                rosterStatus.setText(R.string.roster_load_error);
                adapter.submitList(Collections.emptyList());
                if (state.getErrorMessage() != null) {
                    showLongToast(state.getErrorMessage());
                }
                break;
        }
    }
}

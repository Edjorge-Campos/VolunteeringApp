package com.edjorge.volunteeringapp.ui.roster;

import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.enums.Weekday;
import com.edjorge.volunteeringapp.ui.base.BaseActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ShiftRosterActivity extends BaseActivity {

    private ShiftRosterViewModel viewModel;
    private ShiftRosterAdapter adapter;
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
        adapter = new ShiftRosterAdapter();

        Spinner weekdayPicker = findViewById(R.id.weekdayPicker);
        rosterStatus = findViewById(R.id.rosterStatus);
        RecyclerView recyclerView = findViewById(R.id.shiftRosterRecyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setNestedScrollingEnabled(false);
        recyclerView.setAdapter(adapter);

        List<String> weekdayNames = new ArrayList<>();
        for (Weekday weekday : Weekday.values()) {
            weekdayNames.add(weekday.getDisplayName());
        }
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                this,
                R.layout.item_spinner_selected,
                weekdayNames
        );
        spinnerAdapter.setDropDownViewResource(R.layout.item_spinner_dropdown);
        weekdayPicker.setAdapter(spinnerAdapter);
        weekdayPicker.setSelection(viewModel.getSelectedWeekday().ordinal(), false);
        weekdayPicker.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                viewModel.selectWeekday(Weekday.values()[position], currentUid());
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                adapter.submitList(Collections.emptyList());
                rosterStatus.setText(R.string.roster_select_weekday);
            }
        });

        viewModel.getUiState().observe(this, this::renderState);
        viewModel.initialize(currentUid());
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (reloadOnStart) {
            reloadOnStart = false;
            viewModel.refresh(currentUid());
        }
    }

    @Override
    protected void onStop() {
        reloadOnStart = !isChangingConfigurations() && !isFinishing();
        super.onStop();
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

    @Nullable
    private String currentUid() {
        AuthenticatedUser user = getCurrentAuthenticatedUser();
        return user != null ? user.getUid() : null;
    }
}

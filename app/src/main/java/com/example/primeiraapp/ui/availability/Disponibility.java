package com.example.primeiraapp.ui.availability;

import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;

import com.example.primeiraapp.R;
import com.example.primeiraapp.model.AuthenticatedUser;
import com.example.primeiraapp.model.UserProfile;
import com.example.primeiraapp.model.WeeklyAvailability;
import com.example.primeiraapp.repository.ResultCallback;
import com.example.primeiraapp.repository.UserRepository;
import com.example.primeiraapp.repository.firebase.FirebaseUserRepository;
import com.example.primeiraapp.repository.firebase.FirestoreErrorMapper;
import com.example.primeiraapp.ui.base.BaseActivity;
import com.example.primeiraapp.util.DateFormatUtils;
import com.example.primeiraapp.util.DimensionUtils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;

public class Disponibility extends BaseActivity {

    private static final int FIRST_HOUR = 8;
    private static final int LAST_HOUR = 20;
    private static final int HOUR_COLUMN_WIDTH_DP = 64;
    private static final int DAY_CELL_WIDTH_DP = 96;

    private final UserRepository userRepository = new FirebaseUserRepository();

    private WeeklyAvailability weeklyAvailability = WeeklyAvailability.empty();
    private TableLayout calendarTable;
    private TextView availabilityStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_disponibility);
        bindBackButton(R.id.btnBackDisponibility);

        calendarTable = findViewById(R.id.tableLayoutDisponibility);
        availabilityStatus = findViewById(R.id.availabilityStatus);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            createWeeklyCalendar();
        }
        loadAvailability();
    }

    @RequiresApi(api = Build.VERSION_CODES.O)
    private void createWeeklyCalendar() {
        calendarTable.removeAllViews();

        LocalDate monday = LocalDate.now()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        DateTimeFormatter dayFormatter =
                DateTimeFormatter.ofPattern("EEE\ndd/MM", DateFormatUtils.PT_PT);

        TableRow header = new TableRow(this);
        header.addView(createCell("Hora", HOUR_COLUMN_WIDTH_DP, true, true));
        for (int day = 0; day < 7; day++) {
            String formatted = monday.plusDays(day).format(dayFormatter).replace(".", "");
            if (!formatted.isEmpty()) {
                formatted = Character.toUpperCase(formatted.charAt(0)) + formatted.substring(1);
            }
            header.addView(createCell(formatted, DAY_CELL_WIDTH_DP, true, false));
        }
        calendarTable.addView(header);

        for (int hour = FIRST_HOUR; hour <= LAST_HOUR; hour++) {
            TableRow row = new TableRow(this);
            row.addView(createCell(
                    String.format(DateFormatUtils.PT_PT, "%02d:00", hour),
                    HOUR_COLUMN_WIDTH_DP,
                    true,
                    true
            ));

            for (int day = 0; day < 7; day++) {
                String slotKey = WeeklyAvailability.buildSlotKey(day, hour);
                TextView availabilityCell = createCell("", DAY_CELL_WIDTH_DP, false, false);
                availabilityCell.setTag(slotKey);
                availabilityCell.setOnClickListener(this::toggleAvailability);
                row.addView(availabilityCell);
            }
            calendarTable.addView(row);
        }
    }

    private TextView createCell(String text, int widthDp, boolean header, boolean hourLabel) {
        TextView cell = new TextView(this);
        cell.setText(text);
        cell.setGravity(Gravity.CENTER);
        cell.setMinHeight(dp(44));
        cell.setTextColor(getColorCompat(
                hourLabel ? R.color.text_secondary : R.color.text_primary
        ));
        cell.setTextSize(header ? 12f : 12.5f);
        cell.setTypeface(Typeface.create(
                header ? "sans-serif-medium" : "sans-serif",
                Typeface.NORMAL
        ));
        cell.setPadding(dp(6), dp(10), dp(6), dp(10));

        TableRow.LayoutParams params = new TableRow.LayoutParams(
                dp(widthDp),
                TableRow.LayoutParams.WRAP_CONTENT
        );
        int margin = dp(3);
        params.setMargins(margin, margin, margin, margin);
        cell.setLayoutParams(params);

        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(8));
        background.setColor(getColorCompat(
                header && !hourLabel ? R.color.surface_elevated : R.color.surface
        ));
        background.setStroke(dp(1), getColorCompat(R.color.card_stroke));
        cell.setBackground(background);
        return cell;
    }

    private void toggleAvailability(View view) {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null) {
            showShortToast("Sessão expirada. Faça login novamente.");
            navigateToLoginClearingTask();
            return;
        }

        TextView cell = (TextView) view;
        String slotKey = cell.getTag() != null ? cell.getTag().toString() : null;
        if (!WeeklyAvailability.isValidSlotKey(slotKey)) {
            return;
        }

        weeklyAvailability = weeklyAvailability.toggleSlot(slotKey);
        applyCellVisual(cell, weeklyAvailability.containsSlot(slotKey));
        saveAvailability(currentUser.getUid());
    }

    private void loadAvailability() {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null) {
            updateStatus("Sessão expirada. Faça login novamente.");
            return;
        }

        updateStatus(getString(R.string.disponibility_loading));
        userRepository.getProfile(
                currentUser.getUid(),
                currentUser.getEmail(),
                new ResultCallback<UserProfile>() {
                    @Override
                    public void onSuccess(@Nullable UserProfile profile) {
                        weeklyAvailability = profile != null
                                ? profile.getWeeklyAvailability()
                                : WeeklyAvailability.empty();
                        refreshCalendarSelection();
                        updateStatus(weeklyAvailability.formatEditorSavedStatus());
                    }

                    @Override
                    public void onError(Exception error) {
                        updateStatus("Erro ao carregar a disponibilidade.");
                        showLongToast(FirestoreErrorMapper.toUserMessage(
                                error,
                                "Não foi possível carregar a disponibilidade."
                        ));
                    }
                }
        );
    }

    private void saveAvailability(String uid) {
        updateStatus("A guardar alterações…");
        userRepository.updateAvailability(uid, weeklyAvailability, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                updateStatus(weeklyAvailability.formatEditorSavedStatus());
            }

            @Override
            public void onError(Exception error) {
                updateStatus("Erro ao guardar a disponibilidade.");
                showLongToast(FirestoreErrorMapper.toUserMessage(
                        error,
                        "Não foi possível guardar a disponibilidade."
                ));
            }
        });
    }

    private void refreshCalendarSelection() {
        for (int i = 0; i < calendarTable.getChildCount(); i++) {
            View row = calendarTable.getChildAt(i);
            if (!(row instanceof TableRow)) {
                continue;
            }
            TableRow tableRow = (TableRow) row;
            for (int j = 0; j < tableRow.getChildCount(); j++) {
                View cellView = tableRow.getChildAt(j);
                if (!(cellView instanceof TextView)) {
                    continue;
                }
                TextView cell = (TextView) cellView;
                String tag = cell.getTag() != null ? cell.getTag().toString() : null;
                if (WeeklyAvailability.isValidSlotKey(tag)) {
                    applyCellVisual(cell, weeklyAvailability.containsSlot(tag));
                }
            }
        }
    }

    private void applyCellVisual(TextView cell, boolean selected) {
        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(dp(8));

        if (selected) {
            cell.setText("✓ Disponível");
            cell.setTextColor(getColorCompat(R.color.status_subscribed_text));
            cell.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            background.setColor(getColorCompat(R.color.status_subscribed_bg));
            background.setStroke(dp(1), getColorCompat(R.color.primary));
        } else {
            cell.setText("");
            cell.setTextColor(getColorCompat(R.color.text_primary));
            cell.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            background.setColor(getColorCompat(R.color.surface));
            background.setStroke(dp(1), getColorCompat(R.color.card_stroke));
        }
        cell.setBackground(background);
    }

    private void updateStatus(String message) {
        if (availabilityStatus != null) {
            availabilityStatus.setText(message);
        }
    }

    private int dp(int value) {
        return DimensionUtils.dpToPx(this, value);
    }
}

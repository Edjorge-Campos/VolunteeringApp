package com.edjorge.volunteeringapp.ui.common;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.ColorRes;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.model.enums.Weekday;
import com.edjorge.volunteeringapp.util.DateFormatUtils;
import com.edjorge.volunteeringapp.util.DimensionUtils;

import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public class MonthCalendarView extends LinearLayout {

    public interface OnDateChangeListener {
        void onSelectedDayChange(MonthCalendarView view, int year, int month, int dayOfMonth);
    }

    private final Calendar displayedMonth = Calendar.getInstance();
    private final Calendar selectedDate = Calendar.getInstance();
    private final Set<Integer> openShiftWeekdays = new HashSet<>();
    private final Set<Integer> subscribedWeekdays = new HashSet<>();

    private TextView monthTitleText;
    private TextView todayChip;
    private LinearLayout weeksContainer;
    private OnDateChangeListener onDateChangeListener;

    public MonthCalendarView(Context context) {
        super(context);
        init(context);
    }

    public MonthCalendarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public MonthCalendarView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        setOrientation(VERTICAL);

        displayedMonth.set(Calendar.DAY_OF_MONTH, 1);
        clearTime(displayedMonth);
        clearTime(selectedDate);

        LinearLayout headerRow = new LinearLayout(context);
        headerRow.setOrientation(HORIZONTAL);
        headerRow.setGravity(Gravity.CENTER_VERTICAL);
        headerRow.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));

        ImageButton prevBtn = createNavButton(context, R.drawable.ic_chevron_left, "Mês anterior");
        prevBtn.setOnClickListener(v -> {
            displayedMonth.add(Calendar.MONTH, -1);
            renderCalendar();
        });

        LinearLayout titleWrap = new LinearLayout(context);
        titleWrap.setOrientation(HORIZONTAL);
        titleWrap.setGravity(Gravity.CENTER);
        titleWrap.setLayoutParams(new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));

        monthTitleText = new TextView(context);
        monthTitleText.setTextColor(getColorCompat(R.color.text_primary));
        monthTitleText.setTextSize(17f);
        monthTitleText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleWrap.addView(monthTitleText);

        todayChip = new TextView(context);
        LayoutParams chipParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        chipParams.setMargins(dp(10), 0, 0, 0);
        todayChip.setLayoutParams(chipParams);
        todayChip.setText(R.string.schedule_today_btn);
        todayChip.setTextSize(11f);
        todayChip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        todayChip.setTextColor(getColorCompat(R.color.primary));
        todayChip.setBackgroundResource(R.drawable.bg_badge_neutral);
        todayChip.setPadding(dp(10), dp(4), dp(10), dp(4));
        todayChip.setOnClickListener(v -> jumpToToday());
        titleWrap.addView(todayChip);

        ImageButton nextBtn = createNavButton(context, R.drawable.ic_chevron_right, "Mês seguinte");
        nextBtn.setOnClickListener(v -> {
            displayedMonth.add(Calendar.MONTH, 1);
            renderCalendar();
        });

        headerRow.addView(prevBtn);
        headerRow.addView(titleWrap);
        headerRow.addView(nextBtn);
        addView(headerRow);

        LinearLayout weekdayRow = new LinearLayout(context);
        weekdayRow.setOrientation(HORIZONTAL);
        LayoutParams weekdayRowParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        weekdayRowParams.setMargins(0, dp(16), 0, dp(6));
        weekdayRow.setLayoutParams(weekdayRowParams);

        for (Weekday weekday : Weekday.values()) {
            TextView dayLabel = new TextView(context);
            dayLabel.setLayoutParams(new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            dayLabel.setGravity(Gravity.CENTER);
            dayLabel.setText(weekday.getShortLabel());
            dayLabel.setTextSize(11f);
            dayLabel.setLetterSpacing(0.05f);
            dayLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            dayLabel.setTextColor(getColorCompat(R.color.text_tertiary));
            weekdayRow.addView(dayLabel);
        }
        addView(weekdayRow);

        weeksContainer = new LinearLayout(context);
        weeksContainer.setOrientation(VERTICAL);
        weeksContainer.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(weeksContainer);

        renderCalendar();
    }

    public void setOnDateChangeListener(@Nullable OnDateChangeListener listener) {
        this.onDateChangeListener = listener;
    }

    public void setSelectedDate(int year, int month, int dayOfMonth) {
        selectedDate.set(year, month, dayOfMonth);
        clearTime(selectedDate);
        displayedMonth.set(year, month, 1);
        clearTime(displayedMonth);
        renderCalendar();
    }

    public void setShiftIndicators(@Nullable Set<Integer> openWeekdays,
                                   @Nullable Set<Integer> userSubscribedWeekdays) {
        openShiftWeekdays.clear();
        subscribedWeekdays.clear();
        if (openWeekdays != null) {
            openShiftWeekdays.addAll(openWeekdays);
        }
        if (userSubscribedWeekdays != null) {
            subscribedWeekdays.addAll(userSubscribedWeekdays);
        }
        renderCalendar();
    }

    public Set<Integer> getSubscribedWeekdays() {
        return Collections.unmodifiableSet(subscribedWeekdays);
    }

    private void jumpToToday() {
        Calendar today = Calendar.getInstance();
        clearTime(today);
        selectedDate.setTimeInMillis(today.getTimeInMillis());
        displayedMonth.set(today.get(Calendar.YEAR), today.get(Calendar.MONTH), 1);
        clearTime(displayedMonth);
        renderCalendar();
        notifyDateSelected();
    }

    private void notifyDateSelected() {
        if (onDateChangeListener != null) {
            onDateChangeListener.onSelectedDayChange(
                    this,
                    selectedDate.get(Calendar.YEAR),
                    selectedDate.get(Calendar.MONTH),
                    selectedDate.get(Calendar.DAY_OF_MONTH)
            );
        }
    }

    private void renderCalendar() {
        monthTitleText.setText(DateFormatUtils.formatMonthYearCapitalized(displayedMonth));

        Calendar today = Calendar.getInstance();
        clearTime(today);
        boolean isTodaySelectedAndVisible = isSameDay(selectedDate, today)
                && displayedMonth.get(Calendar.YEAR) == today.get(Calendar.YEAR)
                && displayedMonth.get(Calendar.MONTH) == today.get(Calendar.MONTH);
        todayChip.setVisibility(isTodaySelectedAndVisible ? GONE : VISIBLE);

        weeksContainer.removeAllViews();

        Calendar cursor = (Calendar) displayedMonth.clone();
        cursor.set(Calendar.DAY_OF_MONTH, 1);
        int firstWeekdayOffset = Weekday.fromCalendar(cursor).getZeroBasedIndex();
        int daysInMonth = cursor.getActualMaximum(Calendar.DAY_OF_MONTH);
        int totalCells = firstWeekdayOffset + daysInMonth;
        int weekRows = (int) Math.ceil(totalCells / 7.0);

        int dayCounter = 1;
        for (int row = 0; row < weekRows; row++) {
            LinearLayout weekRow = new LinearLayout(getContext());
            weekRow.setOrientation(HORIZONTAL);
            LayoutParams rowParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            rowParams.setMargins(0, dp(3), 0, dp(3));
            weekRow.setLayoutParams(rowParams);

            for (int col = 0; col < 7; col++) {
                int cellIndex = row * 7 + col;
                if (cellIndex < firstWeekdayOffset || dayCounter > daysInMonth) {
                    View spacer = new View(getContext());
                    spacer.setLayoutParams(new LayoutParams(0, dp(46), 1f));
                    weekRow.addView(spacer);
                } else {
                    Weekday columnWeekday = Weekday.fromZeroBasedIndex(col);
                    weekRow.addView(createDayCell(dayCounter, columnWeekday, today));
                    dayCounter++;
                }
            }
            weeksContainer.addView(weekRow);
        }
    }

    private View createDayCell(int dayOfMonth, @Nullable Weekday weekday, Calendar today) {
        Context context = getContext();
        Calendar cellDate = (Calendar) displayedMonth.clone();
        cellDate.set(Calendar.DAY_OF_MONTH, dayOfMonth);
        clearTime(cellDate);

        int weekdayValue = weekday != null ? weekday.getFirestoreValue() : -1;
        boolean isWeekend = weekday != null && weekday.isWeekend();
        boolean isSelected = isSameDay(cellDate, selectedDate);
        boolean isToday = isSameDay(cellDate, today);
        boolean isSubscribedDay = subscribedWeekdays.contains(weekdayValue);
        boolean hasOpenShifts = openShiftWeekdays.contains(weekdayValue);

        LinearLayout cell = new LinearLayout(context);
        cell.setOrientation(VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        LayoutParams cellParams = new LayoutParams(0, dp(48), 1f);
        cellParams.setMargins(dp(2), 0, dp(2), 0);
        cell.setLayoutParams(cellParams);
        cell.setPadding(0, dp(2), 0, dp(2));
        cell.setClickable(true);
        cell.setFocusable(true);

        GradientDrawable rippleMask = new GradientDrawable();
        rippleMask.setCornerRadius(dp(12));
        rippleMask.setColor(0xFFFFFFFF);
        cell.setBackground(new RippleDrawable(
                ColorStateList.valueOf(0x2634D399),
                null,
                rippleMask
        ));

        TextView dayBadge = new TextView(context);
        dayBadge.setLayoutParams(new LayoutParams(dp(34), dp(34)));
        dayBadge.setGravity(Gravity.CENTER);
        dayBadge.setText(String.valueOf(dayOfMonth));
        dayBadge.setTextSize(14f);

        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(dp(11));

        if (isSelected) {
            badgeBg.setColor(getColorCompat(R.color.primary));
            dayBadge.setTextColor(getColorCompat(R.color.on_primary));
            dayBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        } else if (isToday) {
            badgeBg.setColor(getColorCompat(R.color.surface_elevated));
            badgeBg.setStroke(dp(1), getColorCompat(R.color.primary));
            dayBadge.setTextColor(getColorCompat(R.color.primary));
            dayBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        } else {
            badgeBg.setColor(0x00000000);
            dayBadge.setTextColor(getColorCompat(
                    isWeekend ? R.color.text_secondary : R.color.text_primary
            ));
            dayBadge.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        }
        dayBadge.setBackground(badgeBg);
        cell.addView(dayBadge);

        View dot = new View(context);
        int dotSize = isSubscribedDay ? dp(6) : dp(5);
        LayoutParams dotParams = new LayoutParams(dotSize, dotSize);
        dotParams.setMargins(0, dp(3), 0, 0);
        dot.setLayoutParams(dotParams);

        if (isSubscribedDay || hasOpenShifts) {
            GradientDrawable dotShape = new GradientDrawable();
            dotShape.setShape(GradientDrawable.OVAL);
            dotShape.setColor(getColorCompat(
                    isSubscribedDay ? R.color.primary : R.color.status_available_text
            ));
            dot.setBackground(dotShape);
            dot.setVisibility(VISIBLE);
        } else {
            dot.setVisibility(INVISIBLE);
        }
        cell.addView(dot);

        final int targetYear = cellDate.get(Calendar.YEAR);
        final int targetMonth = cellDate.get(Calendar.MONTH);
        cell.setOnClickListener(v -> {
            selectedDate.set(targetYear, targetMonth, dayOfMonth);
            clearTime(selectedDate);
            renderCalendar();
            notifyDateSelected();
        });

        return cell;
    }

    private ImageButton createNavButton(Context context, int iconRes, String contentDesc) {
        ImageButton button = new ImageButton(context);
        button.setLayoutParams(new LayoutParams(dp(38), dp(38)));
        button.setBackgroundResource(R.drawable.bg_icon_button_surface);
        button.setImageResource(iconRes);
        button.setImageTintList(ColorStateList.valueOf(getColorCompat(R.color.text_primary)));
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dp(8), dp(8), dp(8), dp(8));
        button.setContentDescription(contentDesc);
        return button;
    }

    private boolean isSameDay(Calendar a, Calendar b) {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.MONTH) == b.get(Calendar.MONTH)
                && a.get(Calendar.DAY_OF_MONTH) == b.get(Calendar.DAY_OF_MONTH);
    }

    private void clearTime(Calendar calendar) {
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
    }

    private int getColorCompat(@ColorRes int colorRes) {
        return ContextCompat.getColor(getContext(), colorRes);
    }

    private int dp(int value) {
        return DimensionUtils.dpToPx(getContext(), value);
    }
}

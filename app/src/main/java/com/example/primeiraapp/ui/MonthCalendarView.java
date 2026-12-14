package com.example.primeiraapp.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.example.primeiraapp.R;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Calendário mensal Material 3 personalizado com navegação limpa, espaçamento
 * equilibrado entre dias e indicadores visuais para dia selecionado, dia atual
 * e dias com turnos disponíveis ou inscrições ativas.
 */
public class MonthCalendarView extends LinearLayout {

    public interface OnDateChangeListener {
        void onSelectedDayChange(MonthCalendarView view, int year, int month, int dayOfMonth);
    }

    private static final Locale PT_PT = new Locale("pt", "PT");
    private static final String[] WEEKDAY_LABELS = {"SEG", "TER", "QUA", "QUI", "SEX", "SÁB", "DOM"};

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

        // Cabeçalho de navegação mensal (< Mês Ano [Hoje] >)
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
        LayoutParams titleWrapParams = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
        titleWrap.setLayoutParams(titleWrapParams);

        monthTitleText = new TextView(context);
        monthTitleText.setTextColor(getColorCompat(R.color.text_primary));
        monthTitleText.setTextSize(17f);
        monthTitleText.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        titleWrap.addView(monthTitleText);

        todayChip = new TextView(context);
        LayoutParams chipParams = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        chipParams.setMargins(dpToPx(10), 0, 0, 0);
        todayChip.setLayoutParams(chipParams);
        todayChip.setText(R.string.schedule_today_btn);
        todayChip.setTextSize(11f);
        todayChip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        todayChip.setTextColor(getColorCompat(R.color.primary));
        todayChip.setBackgroundResource(R.drawable.bg_badge_neutral);
        todayChip.setPadding(dpToPx(10), dpToPx(4), dpToPx(10), dpToPx(4));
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

        // Linha dos dias da semana (SEG .. DOM)
        LinearLayout weekdayRow = new LinearLayout(context);
        weekdayRow.setOrientation(HORIZONTAL);
        LayoutParams weekdayRowParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        weekdayRowParams.setMargins(0, dpToPx(16), 0, dpToPx(6));
        weekdayRow.setLayoutParams(weekdayRowParams);

        for (String label : WEEKDAY_LABELS) {
            TextView dayLabel = new TextView(context);
            dayLabel.setLayoutParams(new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
            dayLabel.setGravity(Gravity.CENTER);
            dayLabel.setText(label);
            dayLabel.setTextSize(11f);
            dayLabel.setLetterSpacing(0.05f);
            dayLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            dayLabel.setTextColor(getColorCompat(R.color.text_tertiary));
            weekdayRow.addView(dayLabel);
        }
        addView(weekdayRow);

        // Contentor das semanas do mês
        weeksContainer = new LinearLayout(context);
        weeksContainer.setOrientation(VERTICAL);
        weeksContainer.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(weeksContainer);

        renderCalendar();
    }

    public void setOnDateChangeListener(@Nullable OnDateChangeListener listener) {
        this.onDateChangeListener = listener;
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
        SimpleDateFormat monthFormat = new SimpleDateFormat("MMMM yyyy", PT_PT);
        String rawTitle = monthFormat.format(displayedMonth.getTime());
        String capitalizedTitle = rawTitle.isEmpty()
                ? ""
                : Character.toUpperCase(rawTitle.charAt(0)) + rawTitle.substring(1);
        monthTitleText.setText(capitalizedTitle);

        Calendar today = Calendar.getInstance();
        clearTime(today);
        boolean isTodaySelectedAndVisible = isSameDay(selectedDate, today)
                && displayedMonth.get(Calendar.YEAR) == today.get(Calendar.YEAR)
                && displayedMonth.get(Calendar.MONTH) == today.get(Calendar.MONTH);
        todayChip.setVisibility(isTodaySelectedAndVisible ? GONE : VISIBLE);

        weeksContainer.removeAllViews();

        Calendar cursor = (Calendar) displayedMonth.clone();
        cursor.set(Calendar.DAY_OF_MONTH, 1);
        int firstWeekdayOffset = toMondayZeroIndex(cursor.get(Calendar.DAY_OF_WEEK));
        int daysInMonth = cursor.getActualMaximum(Calendar.DAY_OF_MONTH);
        int totalCells = firstWeekdayOffset + daysInMonth;
        int weekRows = (int) Math.ceil(totalCells / 7.0);

        int dayCounter = 1;
        for (int row = 0; row < weekRows; row++) {
            LinearLayout weekRow = new LinearLayout(getContext());
            weekRow.setOrientation(HORIZONTAL);
            LayoutParams rowParams = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
            rowParams.setMargins(0, dpToPx(3), 0, dpToPx(3));
            weekRow.setLayoutParams(rowParams);

            for (int col = 0; col < 7; col++) {
                int cellIndex = row * 7 + col;
                if (cellIndex < firstWeekdayOffset || dayCounter > daysInMonth) {
                    View spacer = new View(getContext());
                    spacer.setLayoutParams(new LayoutParams(0, dpToPx(46), 1f));
                    weekRow.addView(spacer);
                } else {
                    final int dayOfMonth = dayCounter;
                    weekRow.addView(createDayCell(dayOfMonth, col + 1, today));
                    dayCounter++;
                }
            }
            weeksContainer.addView(weekRow);
        }
    }

    private View createDayCell(int dayOfMonth, int weekdayOneToSeven, Calendar today) {
        Context context = getContext();
        Calendar cellDate = (Calendar) displayedMonth.clone();
        cellDate.set(Calendar.DAY_OF_MONTH, dayOfMonth);
        clearTime(cellDate);

        boolean isSelected = isSameDay(cellDate, selectedDate);
        boolean isToday = isSameDay(cellDate, today);
        boolean isSubscribedDay = subscribedWeekdays.contains(weekdayOneToSeven);
        boolean hasOpenShifts = openShiftWeekdays.contains(weekdayOneToSeven);

        LinearLayout cell = new LinearLayout(context);
        cell.setOrientation(VERTICAL);
        cell.setGravity(Gravity.CENTER_HORIZONTAL);
        LayoutParams cellParams = new LayoutParams(0, dpToPx(48), 1f);
        cellParams.setMargins(dpToPx(2), 0, dpToPx(2), 0);
        cell.setLayoutParams(cellParams);
        cell.setPadding(0, dpToPx(2), 0, dpToPx(2));
        cell.setClickable(true);
        cell.setFocusable(true);

        GradientDrawable rippleMask = new GradientDrawable();
        rippleMask.setCornerRadius(dpToPx(12));
        rippleMask.setColor(0xFFFFFFFF);
        cell.setBackground(new RippleDrawable(
                ColorStateList.valueOf(0x2634D399),
                null,
                rippleMask
        ));

        TextView dayBadge = new TextView(context);
        LayoutParams badgeParams = new LayoutParams(dpToPx(34), dpToPx(34));
        dayBadge.setLayoutParams(badgeParams);
        dayBadge.setGravity(Gravity.CENTER);
        dayBadge.setText(String.valueOf(dayOfMonth));
        dayBadge.setTextSize(14f);

        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(dpToPx(11));

        if (isSelected) {
            badgeBg.setColor(getColorCompat(R.color.primary));
            dayBadge.setTextColor(getColorCompat(R.color.on_primary));
            dayBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        } else if (isToday) {
            badgeBg.setColor(getColorCompat(R.color.surface_elevated));
            badgeBg.setStroke(dpToPx(1), getColorCompat(R.color.primary));
            dayBadge.setTextColor(getColorCompat(R.color.primary));
            dayBadge.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        } else {
            badgeBg.setColor(0x00000000);
            dayBadge.setTextColor(getColorCompat(
                    weekdayOneToSeven >= 6 ? R.color.text_secondary : R.color.text_primary
            ));
            dayBadge.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        }
        dayBadge.setBackground(badgeBg);
        cell.addView(dayBadge);

        // Indicador visual inferior para dias com marcação ativa (verde) ou turnos abertos (azul-celeste)
        View dot = new View(context);
        int dotSize = isSubscribedDay ? dpToPx(6) : dpToPx(5);
        LayoutParams dotParams = new LayoutParams(dotSize, dotSize);
        dotParams.setMargins(0, dpToPx(3), 0, 0);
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
        LayoutParams params = new LayoutParams(dpToPx(38), dpToPx(38));
        button.setLayoutParams(params);
        button.setBackgroundResource(R.drawable.bg_icon_button_surface);
        button.setImageResource(iconRes);
        button.setImageTintList(ColorStateList.valueOf(getColorCompat(R.color.text_primary)));
        button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        button.setPadding(dpToPx(8), dpToPx(8), dpToPx(8), dpToPx(8));
        button.setContentDescription(contentDesc);
        return button;
    }

    private int toMondayZeroIndex(int calendarDayOfWeek) {
        return calendarDayOfWeek == Calendar.SUNDAY ? 6 : calendarDayOfWeek - 2;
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

    private int getColorCompat(int colorRes) {
        return getResources().getColor(colorRes);
    }

    private int dpToPx(int dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}

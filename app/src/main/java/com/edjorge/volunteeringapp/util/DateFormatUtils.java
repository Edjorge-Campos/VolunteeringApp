package com.edjorge.volunteeringapp.util;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public final class DateFormatUtils {

    public static final Locale PT_PT = Locale.forLanguageTag("pt-PT");

    private DateFormatUtils() {
    }

    public static String formatFullDate(Calendar date) {
        SimpleDateFormat formatter = new SimpleDateFormat("EEEE, d 'de' MMMM", PT_PT);
        return formatter.format(date.getTime());
    }

    public static String formatSelectedDayHeader(int year, int monthZeroBased, int dayOfMonth) {
        Calendar selected = Calendar.getInstance();
        selected.set(year, monthZeroBased, dayOfMonth);
        SimpleDateFormat formatter = new SimpleDateFormat("EEEE, d 'de' MMM", PT_PT);
        return formatter.format(selected.getTime());
    }

    public static String formatMonthYearCapitalized(Calendar monthCalendar) {
        SimpleDateFormat monthFormat = new SimpleDateFormat("MMMM yyyy", PT_PT);
        String rawTitle = monthFormat.format(monthCalendar.getTime());
        if (rawTitle.isEmpty()) {
            return "";
        }
        return Character.toUpperCase(rawTitle.charAt(0)) + rawTitle.substring(1);
    }

    public static String formatDayMonth(int day, int month) {
        return String.format(PT_PT, "%02d/%02d", day, month);
    }

    public static String formatIsoDate(int year, int monthZeroBased, int dayOfMonth) {
        return String.format(Locale.ROOT, "%04d-%02d-%02d", year, monthZeroBased + 1, dayOfMonth);
    }

    public static String formatIsoDate(Calendar date) {
        return formatIsoDate(
                date.get(Calendar.YEAR),
                date.get(Calendar.MONTH),
                date.get(Calendar.DAY_OF_MONTH)
        );
    }

    public static String formatDisplayDate(int year, int monthZeroBased, int dayOfMonth) {
        return String.format(PT_PT, "%02d/%02d/%04d", dayOfMonth, monthZeroBased + 1, year);
    }
}

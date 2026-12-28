package com.edjorge.volunteeringapp.domain;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.edjorge.volunteeringapp.model.ShiftSignup;
import com.edjorge.volunteeringapp.model.enums.Weekday;

import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;
import java.util.regex.Pattern;

public final class ShiftReminderCalculator {

    public static final int DEFAULT_LEAD_MINUTES = 60;
    public static final int[] LEAD_TIME_OPTIONS_MINUTES = {30, 60, 120, 1440};
    public static final int ADMIN_ALERT_HOUR = 16;
    public static final int ADMIN_ALERT_MINUTE = 0;
    public static final int MIN_VOLUNTEERS_PER_SHIFT = 3;

    private static final Pattern TIME_PATTERN = Pattern.compile("^\\d{2}:\\d{2}$");
    private static final int REQUEST_CODE_BASE = 10_000;
    private static final int REQUEST_CODE_RANGE = 1_000_000;

    private ShiftReminderCalculator() {
    }

    @Nullable
    public static int[] parseStartHourMinute(@Nullable String inicio) {
        if (inicio == null) {
            return null;
        }
        String trimmed = inicio.trim();
        if (!TIME_PATTERN.matcher(trimmed).matches()) {
            return null;
        }
        int hour = Integer.parseInt(trimmed.substring(0, 2));
        int minute = Integer.parseInt(trimmed.substring(3, 5));
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
            return null;
        }
        return new int[]{hour, minute};
    }

    public static long computeNextTriggerMillis(
            @Nullable Weekday weekday,
            @Nullable String inicio,
            int leadMinutes,
            long nowMillis,
            @NonNull TimeZone timeZone
    ) {
        if (weekday == null || leadMinutes < 0) {
            return -1L;
        }
        int[] parsed = parseStartHourMinute(inicio);
        if (parsed == null) {
            return -1L;
        }

        Calendar shiftCal = Calendar.getInstance(timeZone);
        shiftCal.setTimeInMillis(nowMillis);
        shiftCal.set(Calendar.SECOND, 0);
        shiftCal.set(Calendar.MILLISECOND, 0);
        shiftCal.set(Calendar.HOUR_OF_DAY, parsed[0]);
        shiftCal.set(Calendar.MINUTE, parsed[1]);

        int daysAhead = (weekday.getCalendarConstant() - shiftCal.get(Calendar.DAY_OF_WEEK) + 7) % 7;
        shiftCal.add(Calendar.DAY_OF_YEAR, daysAhead);

        Calendar triggerCal = (Calendar) shiftCal.clone();
        triggerCal.add(Calendar.MINUTE, -leadMinutes);

        while (triggerCal.getTimeInMillis() <= nowMillis) {
            shiftCal.add(Calendar.DAY_OF_YEAR, 7);
            triggerCal = (Calendar) shiftCal.clone();
            triggerCal.add(Calendar.MINUTE, -leadMinutes);
        }

        return triggerCal.getTimeInMillis();
    }

    public static int buildRequestCode(@Nullable String shiftId) {
        if (shiftId == null || shiftId.trim().isEmpty()) {
            return REQUEST_CODE_BASE;
        }
        return ((shiftId.trim().hashCode() & 0x7FFFFFFF) % REQUEST_CODE_RANGE) + REQUEST_CODE_BASE;
    }

    public static int indexOfLeadMinutes(int leadMinutes) {
        for (int i = 0; i < LEAD_TIME_OPTIONS_MINUTES.length; i++) {
            if (LEAD_TIME_OPTIONS_MINUTES[i] == leadMinutes) {
                return i;
            }
        }
        return 1;
    }

    public static long computeNextDailyTimeMillis(
            int hour,
            int minute,
            long nowMillis,
            @NonNull TimeZone timeZone
    ) {
        if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
            return -1L;
        }
        Calendar target = Calendar.getInstance(timeZone);
        target.setTimeInMillis(nowMillis);
        target.set(Calendar.HOUR_OF_DAY, hour);
        target.set(Calendar.MINUTE, minute);
        target.set(Calendar.SECOND, 0);
        target.set(Calendar.MILLISECOND, 0);
        if (target.getTimeInMillis() <= nowMillis) {
            target.add(Calendar.DAY_OF_YEAR, 1);
        }
        return target.getTimeInMillis();
    }

    public static int countEffectiveSignups(
            @Nullable List<ShiftSignup> signups,
            @Nullable Set<String> absentUserIds
    ) {
        if (signups == null || signups.isEmpty()) {
            return 0;
        }
        Set<String> counted = new HashSet<>();
        for (ShiftSignup signup : signups) {
            if (signup == null || signup.getUserId() == null) {
                continue;
            }
            String uid = signup.getUserId().trim();
            if (uid.isEmpty()) {
                continue;
            }
            if (absentUserIds != null && absentUserIds.contains(uid)) {
                continue;
            }
            counted.add(uid);
        }
        return counted.size();
    }
}

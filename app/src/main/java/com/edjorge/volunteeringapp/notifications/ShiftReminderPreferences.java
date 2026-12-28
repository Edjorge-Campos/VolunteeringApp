package com.edjorge.volunteeringapp.notifications;

import android.content.Context;
import android.content.SharedPreferences;

import com.edjorge.volunteeringapp.domain.ShiftReminderCalculator;
import com.edjorge.volunteeringapp.util.DateFormatUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ShiftReminderPreferences {

    private static final String PREFS_NAME = "shift_reminders_prefs";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_LEAD_MINUTES = "lead_minutes";
    private static final String KEY_ENTRIES = "entries";
    private static final String KEY_SKIPPED_DATES = "skipped_shift_dates";
    private static final String KEY_ADMIN_ALERTS_ENABLED = "admin_alerts_enabled";
    private static final String KEY_LAST_ADMIN_ALERT_DATE = "last_admin_alert_date";

    private ShiftReminderPreferences() {
    }

    public static boolean isEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ENABLED, true);
    }

    public static void setEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    public static int getLeadMinutes(Context context) {
        return prefs(context).getInt(KEY_LEAD_MINUTES, ShiftReminderCalculator.DEFAULT_LEAD_MINUTES);
    }

    public static void setLeadMinutes(Context context, int leadMinutes) {
        prefs(context).edit().putInt(KEY_LEAD_MINUTES, leadMinutes).apply();
    }

    public static List<ScheduledReminderEntry> getEntries(Context context) {
        Set<String> stored = prefs(context).getStringSet(KEY_ENTRIES, null);
        List<ScheduledReminderEntry> entries = new ArrayList<>();
        if (stored == null || stored.isEmpty()) {
            return entries;
        }
        Set<String> copy = new HashSet<>(stored);
        for (String raw : copy) {
            ScheduledReminderEntry parsed = ScheduledReminderEntry.parse(raw);
            if (parsed != null) {
                entries.add(parsed);
            }
        }
        return entries;
    }

    public static void saveEntries(Context context, List<ScheduledReminderEntry> entries) {
        Set<String> serialized = new HashSet<>();
        if (entries != null) {
            for (ScheduledReminderEntry entry : entries) {
                if (entry != null) {
                    serialized.add(entry.serialize());
                }
            }
        }
        prefs(context).edit().putStringSet(KEY_ENTRIES, serialized).apply();
    }

    public static void markShiftDateSkipped(Context context, String isoDate, String shiftId) {
        if (isoDate == null || shiftId == null) {
            return;
        }
        String key = buildSkippedKey(isoDate, shiftId);
        Set<String> updated = pruneOldSkipped(prefs(context).getStringSet(KEY_SKIPPED_DATES, null));
        updated.add(key);
        prefs(context).edit().putStringSet(KEY_SKIPPED_DATES, updated).apply();
    }

    public static void unmarkShiftDateSkipped(Context context, String isoDate, String shiftId) {
        if (isoDate == null || shiftId == null) {
            return;
        }
        String key = buildSkippedKey(isoDate, shiftId);
        Set<String> updated = pruneOldSkipped(prefs(context).getStringSet(KEY_SKIPPED_DATES, null));
        updated.remove(key);
        prefs(context).edit().putStringSet(KEY_SKIPPED_DATES, updated).apply();
    }

    public static boolean isShiftDateSkipped(Context context, String isoDate, String shiftId) {
        if (isoDate == null || shiftId == null) {
            return false;
        }
        Set<String> stored = prefs(context).getStringSet(KEY_SKIPPED_DATES, null);
        if (stored == null || stored.isEmpty()) {
            return false;
        }
        return stored.contains(buildSkippedKey(isoDate, shiftId));
    }

    public static boolean isAdminAlertsEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ADMIN_ALERTS_ENABLED, false);
    }

    public static void setAdminAlertsEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_ADMIN_ALERTS_ENABLED, enabled).apply();
    }

    public static String getLastAdminAlertDate(Context context) {
        return prefs(context).getString(KEY_LAST_ADMIN_ALERT_DATE, "");
    }

    public static void setLastAdminAlertDate(Context context, String isoDate) {
        prefs(context).edit().putString(KEY_LAST_ADMIN_ALERT_DATE, isoDate == null ? "" : isoDate).apply();
    }

    public static void clearAdminAlerts(Context context) {
        prefs(context).edit()
                .remove(KEY_ADMIN_ALERTS_ENABLED)
                .remove(KEY_LAST_ADMIN_ALERT_DATE)
                .apply();
    }

    public static void clearEntries(Context context) {
        prefs(context).edit()
                .remove(KEY_ENTRIES)
                .remove(KEY_SKIPPED_DATES)
                .apply();
    }

    private static String buildSkippedKey(String isoDate, String shiftId) {
        return isoDate.trim() + "|" + shiftId.trim();
    }

    private static Set<String> pruneOldSkipped(Set<String> rawSet) {
        Set<String> result = new HashSet<>();
        if (rawSet == null || rawSet.isEmpty()) {
            return result;
        }
        String todayIso = DateFormatUtils.formatIsoDate(Calendar.getInstance());
        for (String item : rawSet) {
            if (item == null || item.length() < 12) {
                continue;
            }
            String datePart = item.substring(0, 10);
            if (datePart.compareTo(todayIso) >= 0) {
                result.add(item);
            }
        }
        return result;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }
}

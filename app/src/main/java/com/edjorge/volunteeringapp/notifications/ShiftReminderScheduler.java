package com.edjorge.volunteeringapp.notifications;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.domain.ShiftReminderCalculator;
import com.edjorge.volunteeringapp.model.Shift;
import com.edjorge.volunteeringapp.model.enums.Weekday;
import com.edjorge.volunteeringapp.ui.roster.ShiftRosterActivity;
import com.edjorge.volunteeringapp.ui.schedule.SchedulePage;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TimeZone;

public final class ShiftReminderScheduler {

    public static final String CHANNEL_ID = "shift_reminders";
    public static final String EXTRA_SHIFT_ID = "extra_shift_id";
    public static final String EXTRA_WEEKDAY = "extra_weekday";
    public static final String EXTRA_START_TIME = "extra_start_time";
    public static final String EXTRA_LEAD_MINUTES = "extra_lead_minutes";

    private static final long AFTER_FIRE_ADVANCE_MS = 60_000L;

    private ShiftReminderScheduler() {
    }

    public static void ensureNotificationChannel(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
        );
        channel.setDescription(context.getString(R.string.reminder_channel_description));
        manager.createNotificationChannel(channel);
    }

    public static boolean hasNotificationPermission(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true;
        }
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
    }

    public static void syncSubscribedShifts(
            Context context,
            List<Shift> allOpenShifts,
            Set<String> subscribedShiftIds
    ) {
        Context appContext = context.getApplicationContext();
        List<ScheduledReminderEntry> existingEntries = ShiftReminderPreferences.getEntries(appContext);

        List<ScheduledReminderEntry> newEntries = new ArrayList<>();
        Set<String> newShiftIds = new HashSet<>();
        if (allOpenShifts != null && subscribedShiftIds != null) {
            for (Shift shift : allOpenShifts) {
                if (shift == null || !shift.isOpen()) {
                    continue;
                }
                String shiftId = shift.getId();
                if (shiftId == null || !subscribedShiftIds.contains(shiftId)) {
                    continue;
                }
                Weekday weekday = shift.getWeekday();
                if (weekday == null || ShiftReminderCalculator.parseStartHourMinute(shift.getInicio()) == null) {
                    continue;
                }
                ScheduledReminderEntry entry = new ScheduledReminderEntry(
                        shiftId,
                        weekday.getFirestoreValue(),
                        shift.getInicio().trim()
                );
                if (newShiftIds.add(entry.getShiftId())) {
                    newEntries.add(entry);
                }
            }
        }

        for (ScheduledReminderEntry oldEntry : existingEntries) {
            if (!newShiftIds.contains(oldEntry.getShiftId())) {
                cancelAlarm(appContext, oldEntry.getShiftId());
            }
        }

        ShiftReminderPreferences.saveEntries(appContext, newEntries);

        if (ShiftReminderPreferences.isEnabled(appContext)) {
            int leadMinutes = ShiftReminderPreferences.getLeadMinutes(appContext);
            long nowMillis = System.currentTimeMillis();
            for (ScheduledReminderEntry entry : newEntries) {
                scheduleAlarm(appContext, entry, leadMinutes, nowMillis);
            }
        } else {
            for (ScheduledReminderEntry entry : newEntries) {
                cancelAlarm(appContext, entry.getShiftId());
            }
        }
    }

    public static void rescheduleAll(Context context) {
        Context appContext = context.getApplicationContext();
        List<ScheduledReminderEntry> entries = ShiftReminderPreferences.getEntries(appContext);
        if (ShiftReminderPreferences.isEnabled(appContext)) {
            int leadMinutes = ShiftReminderPreferences.getLeadMinutes(appContext);
            long nowMillis = System.currentTimeMillis();
            for (ScheduledReminderEntry entry : entries) {
                scheduleAlarm(appContext, entry, leadMinutes, nowMillis);
            }
        } else {
            for (ScheduledReminderEntry entry : entries) {
                cancelAlarm(appContext, entry.getShiftId());
            }
        }
    }

    public static void scheduleNextOccurrenceAfterFire(
            Context context,
            ScheduledReminderEntry entry,
            int leadMinutes
    ) {
        Context appContext = context.getApplicationContext();
        scheduleAlarm(appContext, entry, leadMinutes, System.currentTimeMillis() + AFTER_FIRE_ADVANCE_MS);
    }

    public static boolean sendTestReminderNotification(Context context) {
        return sendCustomTestNotification(
                context,
                "Lembrete de turno (teste)",
                "Notificação de teste — toca para abrir os turnos.",
                false
        );
    }

    public static boolean sendCustomTestNotification(
            Context context,
            String title,
            String body,
            boolean highPriority
    ) {
        Context appContext = context.getApplicationContext();
        String channelId = highPriority ? AdminLowAttendanceScheduler.CHANNEL_ID : CHANNEL_ID;
        if (highPriority) {
            AdminLowAttendanceScheduler.ensureNotificationChannel(appContext);
        } else {
            ensureNotificationChannel(appContext);
        }
        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(appContext);
        if (!hasNotificationPermission(appContext) || !notificationManager.areNotificationsEnabled()) {
            return false;
        }
        String cleanTitle = title == null ? "" : title.trim();
        String cleanBody = body == null ? "" : body.trim();
        int notificationId = 9_100 + (int) (Math.abs(System.currentTimeMillis()) % 899);

        Intent targetIntent = new Intent(
                appContext,
                highPriority ? ShiftRosterActivity.class : SchedulePage.class
        );
        targetIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(
                appContext,
                notificationId,
                targetIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        NotificationCompat.Builder builder = new NotificationCompat.Builder(appContext, channelId)
                .setSmallIcon(R.drawable.ic_clock)
                .setContentTitle(cleanTitle)
                .setContentText(cleanBody)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(cleanBody))
                .setPriority(highPriority ? NotificationCompat.PRIORITY_HIGH : NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(contentIntent);
        try {
            notificationManager.notify(notificationId, builder.build());
            return true;
        } catch (SecurityException ignored) {
            return false;
        }
    }

    public static void clearAll(Context context) {
        Context appContext = context.getApplicationContext();
        List<ScheduledReminderEntry> entries = ShiftReminderPreferences.getEntries(appContext);
        for (ScheduledReminderEntry entry : entries) {
            cancelAlarm(appContext, entry.getShiftId());
        }
        ShiftReminderPreferences.clearEntries(appContext);
    }

    private static void scheduleAlarm(
            Context context,
            ScheduledReminderEntry entry,
            int leadMinutes,
            long nowMillis
    ) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }
        long triggerAtMillis = ShiftReminderCalculator.computeNextTriggerMillis(
                entry.getWeekday(),
                entry.getInicio(),
                leadMinutes,
                nowMillis,
                TimeZone.getDefault()
        );
        if (triggerAtMillis <= 0L) {
            return;
        }

        Intent intent = new Intent(context, ShiftReminderReceiver.class);
        intent.putExtra(EXTRA_SHIFT_ID, entry.getShiftId());
        intent.putExtra(EXTRA_WEEKDAY, entry.getDiaDaSemana());
        intent.putExtra(EXTRA_START_TIME, entry.getInicio());
        intent.putExtra(EXTRA_LEAD_MINUTES, leadMinutes);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                ShiftReminderCalculator.buildRequestCode(entry.getShiftId()),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
    }

    private static void cancelAlarm(Context context, String shiftId) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }
        Intent intent = new Intent(context, ShiftReminderReceiver.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                ShiftReminderCalculator.buildRequestCode(shiftId),
                intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE
        );
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent);
            pendingIntent.cancel();
        }
    }
}

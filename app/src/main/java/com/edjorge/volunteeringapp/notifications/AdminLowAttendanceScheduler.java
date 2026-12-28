package com.edjorge.volunteeringapp.notifications;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import com.edjorge.volunteeringapp.domain.ShiftReminderCalculator;

import java.util.TimeZone;

public final class AdminLowAttendanceScheduler {

    public static final String CHANNEL_ID = "admin_shift_alerts";
    static final int REQUEST_CODE = 9_001;
    private static final long AFTER_FIRE_ADVANCE_MS = 60_000L;

    private AdminLowAttendanceScheduler() {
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
                "Alertas de turnos (admin)",
                NotificationManager.IMPORTANCE_HIGH
        );
        channel.setDescription("Avisa os administradores às 16:00 quando um turno do dia tem menos de 3 voluntários.");
        manager.createNotificationChannel(channel);
    }

    public static void syncAdminAlertSchedule(Context context, boolean isAdmin) {
        Context appContext = context.getApplicationContext();
        ShiftReminderPreferences.setAdminAlertsEnabled(appContext, isAdmin);
        if (isAdmin) {
            scheduleAt(appContext, System.currentTimeMillis());
        } else {
            cancelAlarm(appContext);
        }
    }

    public static void rescheduleIfAdmin(Context context) {
        Context appContext = context.getApplicationContext();
        if (ShiftReminderPreferences.isAdminAlertsEnabled(appContext)) {
            scheduleAt(appContext, System.currentTimeMillis());
        } else {
            cancelAlarm(appContext);
        }
    }

    public static void scheduleNextDay(Context context) {
        scheduleAt(context.getApplicationContext(), System.currentTimeMillis() + AFTER_FIRE_ADVANCE_MS);
    }

    public static void clear(Context context) {
        Context appContext = context.getApplicationContext();
        cancelAlarm(appContext);
        ShiftReminderPreferences.clearAdminAlerts(appContext);
    }

    private static void scheduleAt(Context context, long nowMillis) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }
        long triggerAtMillis = ShiftReminderCalculator.computeNextDailyTimeMillis(
                ShiftReminderCalculator.ADMIN_ALERT_HOUR,
                ShiftReminderCalculator.ADMIN_ALERT_MINUTE,
                nowMillis,
                TimeZone.getDefault()
        );
        if (triggerAtMillis <= 0L) {
            return;
        }

        Intent intent = new Intent(context, AdminLowAttendanceReceiver.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent);
    }

    private static void cancelAlarm(Context context) {
        AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }
        Intent intent = new Intent(context, AdminLowAttendanceReceiver.class);
        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE
        );
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent);
            pendingIntent.cancel();
        }
    }
}

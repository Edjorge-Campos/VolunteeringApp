package com.edjorge.volunteeringapp.notifications;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.domain.ShiftReminderCalculator;
import com.edjorge.volunteeringapp.model.enums.Weekday;
import com.edjorge.volunteeringapp.ui.schedule.SchedulePage;
import com.edjorge.volunteeringapp.util.DateFormatUtils;

import java.util.Calendar;
import java.util.List;

public class ShiftReminderReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) {
            return;
        }
        String shiftId = intent.getStringExtra(ShiftReminderScheduler.EXTRA_SHIFT_ID);
        int weekdayValue = intent.getIntExtra(ShiftReminderScheduler.EXTRA_WEEKDAY, -1);
        String startTime = intent.getStringExtra(ShiftReminderScheduler.EXTRA_START_TIME);

        if (shiftId == null || shiftId.trim().isEmpty()
                || !Weekday.isValidFirestoreValue(weekdayValue)
                || ShiftReminderCalculator.parseStartHourMinute(startTime) == null) {
            return;
        }
        if (!ShiftReminderPreferences.isEnabled(context)) {
            return;
        }

        List<ScheduledReminderEntry> entries = ShiftReminderPreferences.getEntries(context);
        boolean stillSubscribed = false;
        for (ScheduledReminderEntry stored : entries) {
            if (stored.getShiftId().equals(shiftId.trim())) {
                stillSubscribed = true;
                break;
            }
        }
        if (!stillSubscribed) {
            return;
        }

        ScheduledReminderEntry entry = new ScheduledReminderEntry(shiftId, weekdayValue, startTime);
        ShiftReminderScheduler.scheduleNextOccurrenceAfterFire(
                context,
                entry,
                ShiftReminderPreferences.getLeadMinutes(context)
        );

        String todayIso = DateFormatUtils.formatIsoDate(Calendar.getInstance());
        if (ShiftReminderPreferences.isShiftDateSkipped(context, todayIso, shiftId)) {
            return;
        }

        ShiftReminderScheduler.ensureNotificationChannel(context);
        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(context);
        if (!ShiftReminderScheduler.hasNotificationPermission(context)
                || !notificationManager.areNotificationsEnabled()) {
            return;
        }

        Intent openSchedule = new Intent(context, SchedulePage.class);
        openSchedule.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(
                context,
                ShiftReminderCalculator.buildRequestCode(shiftId),
                openSchedule,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String weekdayName = Weekday.formatDisplayNameOrDefault(weekdayValue, "turno semanal");
        NotificationCompat.Builder builder = new NotificationCompat.Builder(
                context,
                ShiftReminderScheduler.CHANNEL_ID
        )
                .setSmallIcon(R.drawable.ic_clock)
                .setContentTitle(context.getString(R.string.reminder_notification_title))
                .setContentText(context.getString(R.string.reminder_notification_body, weekdayName, startTime.trim()))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(contentIntent);

        try {
            notificationManager.notify(ShiftReminderCalculator.buildRequestCode(shiftId), builder.build());
        } catch (SecurityException ignored) {
        }
    }
}

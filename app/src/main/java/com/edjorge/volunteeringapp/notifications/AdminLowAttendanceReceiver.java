package com.edjorge.volunteeringapp.notifications;

import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import com.edjorge.volunteeringapp.R;
import com.edjorge.volunteeringapp.domain.ShiftReminderCalculator;
import com.edjorge.volunteeringapp.model.Shift;
import com.edjorge.volunteeringapp.model.ShiftSignup;
import com.edjorge.volunteeringapp.model.enums.UserRole;
import com.edjorge.volunteeringapp.model.enums.Weekday;
import com.edjorge.volunteeringapp.repository.AuthRepository;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.ShiftRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseAuthRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseShiftRepository;
import com.edjorge.volunteeringapp.ui.roster.ShiftRosterActivity;
import com.edjorge.volunteeringapp.util.DateFormatUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

public class AdminLowAttendanceReceiver extends BroadcastReceiver {

    private static final long ASYNC_TIMEOUT_MS = 8_000L;

    @Override
    public void onReceive(Context context, Intent intent) {
        if (!ShiftReminderPreferences.isAdminAlertsEnabled(context)) {
            return;
        }
        AdminLowAttendanceScheduler.scheduleNextDay(context);

        String todayIso = DateFormatUtils.formatIsoDate(Calendar.getInstance());
        if (todayIso.equals(ShiftReminderPreferences.getLastAdminAlertDate(context))) {
            return;
        }

        AuthRepository authRepository = new FirebaseAuthRepository();
        if (authRepository.getCurrentUser() == null) {
            return;
        }

        final PendingResult pendingResult = goAsync();
        final AtomicBoolean finished = new AtomicBoolean(false);
        final Handler handler = new Handler(Looper.getMainLooper());
        final Runnable finishOnce = () -> {
            if (finished.compareAndSet(false, true)) {
                pendingResult.finish();
            }
        };
        handler.postDelayed(finishOnce, ASYNC_TIMEOUT_MS);

        Context appContext = context.getApplicationContext();
        authRepository.resolveCurrentUserRole(new ResultCallback<UserRole>() {
            @Override
            public void onSuccess(UserRole role) {
                if (role == null || !role.isAdmin()) {
                    AdminLowAttendanceScheduler.clear(appContext);
                    finishOnce.run();
                    return;
                }
                checkTodayShifts(appContext, todayIso, finishOnce);
            }

            @Override
            public void onError(Exception error) {
                finishOnce.run();
            }
        });
    }

    private void checkTodayShifts(Context context, String todayIso, Runnable finishOnce) {
        ShiftRepository shiftRepository = new FirebaseShiftRepository();
        shiftRepository.getOpenShiftsByWeekday(Weekday.today(), new ResultCallback<List<Shift>>() {
            @Override
            public void onSuccess(List<Shift> shifts) {
                if (shifts == null || shifts.isEmpty()) {
                    finishOnce.run();
                    return;
                }

                AtomicInteger remaining = new AtomicInteger(shifts.size());
                List<String> lowShifts = Collections.synchronizedList(new ArrayList<>());

                for (Shift shift : shifts) {
                    shiftRepository.getShiftSignups(shift.getId(), new ResultCallback<List<ShiftSignup>>() {
                        @Override
                        public void onSuccess(List<ShiftSignup> signups) {
                            shiftRepository.getShiftAbsencesForDate(
                                    shift.getId(),
                                    todayIso,
                                    new ResultCallback<Set<String>>() {
                                        @Override
                                        public void onSuccess(Set<String> absentIds) {
                                            evaluateShift(shift, signups, absentIds, lowShifts);
                                            if (remaining.decrementAndGet() == 0) {
                                                notifyIfNeeded(context, todayIso, lowShifts);
                                                finishOnce.run();
                                            }
                                        }

                                        @Override
                                        public void onError(Exception error) {
                                            evaluateShift(shift, signups, Collections.emptySet(), lowShifts);
                                            if (remaining.decrementAndGet() == 0) {
                                                notifyIfNeeded(context, todayIso, lowShifts);
                                                finishOnce.run();
                                            }
                                        }
                                    }
                            );
                        }

                        @Override
                        public void onError(Exception error) {
                            if (remaining.decrementAndGet() == 0) {
                                notifyIfNeeded(context, todayIso, lowShifts);
                                finishOnce.run();
                            }
                        }
                    });
                }
            }

            @Override
            public void onError(Exception error) {
                finishOnce.run();
            }
        });
    }

    private void evaluateShift(
            Shift shift,
            List<ShiftSignup> signups,
            Set<String> absentIds,
            List<String> lowShifts
    ) {
        int confirmed = ShiftReminderCalculator.countEffectiveSignups(signups, absentIds);
        if (confirmed < ShiftReminderCalculator.MIN_VOLUNTEERS_PER_SHIFT) {
            lowShifts.add(shift.getFormattedStartTime() + " (" + confirmed + " confirmado"
                    + (confirmed == 1 ? ")" : "s)"));
        }
    }

    private void notifyIfNeeded(Context context, String todayIso, List<String> lowShifts) {
        if (lowShifts.isEmpty()) {
            return;
        }
        ShiftReminderPreferences.setLastAdminAlertDate(context, todayIso);
        AdminLowAttendanceScheduler.ensureNotificationChannel(context);

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(context);
        if (!ShiftReminderScheduler.hasNotificationPermission(context)
                || !notificationManager.areNotificationsEnabled()) {
            return;
        }

        Collections.sort(lowShifts);
        String summary = android.text.TextUtils.join(", ", lowShifts);

        Intent openRoster = new Intent(context, ShiftRosterActivity.class);
        openRoster.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentIntent = PendingIntent.getActivity(
                context,
                AdminLowAttendanceScheduler.REQUEST_CODE,
                openRoster,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(
                context,
                AdminLowAttendanceScheduler.CHANNEL_ID
        )
                .setSmallIcon(R.drawable.ic_clock)
                .setContentTitle("Poucos voluntários hoje")
                .setContentText("Turnos com menos de 3 inscritos: " + summary)
                .setStyle(new NotificationCompat.BigTextStyle()
                        .bigText("Os seguintes turnos de hoje têm menos de 3 voluntários confirmados: " + summary))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(contentIntent);

        try {
            notificationManager.notify(AdminLowAttendanceScheduler.REQUEST_CODE, builder.build());
        } catch (SecurityException ignored) {
        }
    }
}

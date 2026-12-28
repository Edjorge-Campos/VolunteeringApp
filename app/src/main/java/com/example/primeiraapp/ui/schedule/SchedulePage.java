package com.example.primeiraapp.ui.schedule;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.example.primeiraapp.R;
import com.example.primeiraapp.model.AuthenticatedUser;
import com.example.primeiraapp.model.Shift;
import com.example.primeiraapp.model.UserProfile;
import com.example.primeiraapp.model.enums.Weekday;
import com.example.primeiraapp.repository.ResultCallback;
import com.example.primeiraapp.repository.ShiftRepository;
import com.example.primeiraapp.repository.firebase.FirebaseShiftRepository;
import com.example.primeiraapp.repository.firebase.FirebaseUserRepository;
import com.example.primeiraapp.repository.firebase.FirestoreErrorMapper;
import com.example.primeiraapp.repository.UserRepository;
import com.example.primeiraapp.ui.base.BaseActivity;
import com.example.primeiraapp.ui.common.MonthCalendarView;
import com.example.primeiraapp.util.AppLogger;
import com.example.primeiraapp.util.DateFormatUtils;

import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SchedulePage extends BaseActivity implements ShiftCardBinder.ShiftActionListener {

    private static final String TAG = "SchedulePage";

    private final ShiftRepository shiftRepository = new FirebaseShiftRepository();
    private final UserRepository userRepository = new FirebaseUserRepository();
    private final Set<String> subscribedShiftIds = new HashSet<>();

    private ShiftCardBinder shiftCardBinder;
    private MonthCalendarView calendarView;
    private LinearLayout shiftListContainer;
    private TextView emptyState;
    private TextView selectedDayHeader;
    private TextView shiftCountBadge;
    private Weekday selectedWeekday = Weekday.today();
    private long shiftLoadGeneration;
    private long calendarRefreshGeneration;
    private boolean reloadAfterStop;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_schedule_page);
        bindBackButton(R.id.btnBackSchedule);

        shiftCardBinder = new ShiftCardBinder(this);
        calendarView = findViewById(R.id.scheduleCalendar);
        shiftListContainer = findViewById(R.id.shiftListContainer);
        emptyState = findViewById(R.id.emptyState);
        selectedDayHeader = findViewById(R.id.selectedDayHeader);
        shiftCountBadge = findViewById(R.id.shiftCountBadge);

        calendarView.setOnDateChangeListener((view, year, month, dayOfMonth) -> {
            updateSelectedDateHeader(year, month, dayOfMonth);
            selectedWeekday = Weekday.fromDate(year, month, dayOfMonth);
            loadShiftsForWeekday(selectedWeekday);
        });

        Calendar today = Calendar.getInstance();
        int year = today.get(Calendar.YEAR);
        int month = today.get(Calendar.MONTH);
        int day = today.get(Calendar.DAY_OF_MONTH);
        updateSelectedDateHeader(year, month, day);
        selectedWeekday = Weekday.fromCalendar(today);

        loadShiftsForWeekday(selectedWeekday);
        refreshCalendarIndicators();
    }

    private void updateSelectedDateHeader(int year, int month, int dayOfMonth) {
        if (selectedDayHeader != null) {
            selectedDayHeader.setText(
                    "Turnos · " + DateFormatUtils.formatSelectedDayHeader(year, month, dayOfMonth)
            );
        }
    }

    private void refreshCalendarIndicators() {
        if (calendarView == null) {
            return;
        }
        long requestGeneration = ++calendarRefreshGeneration;
        shiftRepository.getAllOpenShifts(new ResultCallback<List<Shift>>() {
            @Override
            public void onSuccess(List<Shift> allOpenShifts) {
                if (!isCurrentCalendarRefresh(requestGeneration)) {
                    return;
                }
                Set<Integer> openWeekdays = extractValidWeekdays(allOpenShifts);
                AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
                if (currentUser == null || allOpenShifts.isEmpty()) {
                    calendarView.setShiftIndicators(openWeekdays, Collections.emptySet());
                    return;
                }

                shiftRepository.getSubscribedShiftIds(
                        currentUser.getUid(),
                        allOpenShifts,
                        new ResultCallback<Set<String>>() {
                            @Override
                            public void onSuccess(Set<String> subscribedIds) {
                                if (!isCurrentCalendarRefresh(requestGeneration)) {
                                    return;
                                }
                                Set<Integer> subscribedWeekdays = new HashSet<>();
                                for (Shift shift : allOpenShifts) {
                                    if (subscribedIds.contains(shift.getId())
                                            && Weekday.isValidFirestoreValue(shift.getDiaDaSemana())) {
                                        subscribedWeekdays.add(shift.getDiaDaSemana());
                                    }
                                }
                                calendarView.setShiftIndicators(openWeekdays, subscribedWeekdays);
                            }

                            @Override
                            public void onError(Exception error) {
                                if (isCurrentCalendarRefresh(requestGeneration)) {
                                    calendarView.setShiftIndicators(openWeekdays, Collections.emptySet());
                                }
                            }
                        }
                );
            }

            @Override
            public void onError(Exception error) {
                if (isCurrentCalendarRefresh(requestGeneration)) {
                    AppLogger.w(TAG, "Não foi possível carregar indicadores mensais", error);
                }
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (reloadAfterStop) {
            reloadAfterStop = false;
            loadShiftsForWeekday(selectedWeekday);
            refreshCalendarIndicators();
        }
    }

    @Override
    protected void onStop() {
        shiftLoadGeneration++;
        calendarRefreshGeneration++;
        reloadAfterStop = true;
        super.onStop();
    }

    private boolean isCurrentShiftLoad(long requestGeneration) {
        return requestGeneration == shiftLoadGeneration && !isFinishing() && !isDestroyed();
    }

    private boolean isCurrentCalendarRefresh(long requestGeneration) {
        return requestGeneration == calendarRefreshGeneration && !isFinishing() && !isDestroyed();
    }

    private Set<Integer> extractValidWeekdays(List<Shift> shifts) {
        Set<Integer> weekdays = new HashSet<>();
        for (Shift shift : shifts) {
            if (Weekday.isValidFirestoreValue(shift.getDiaDaSemana())) {
                weekdays.add(shift.getDiaDaSemana());
            }
        }
        return weekdays;
    }

    private void loadShiftsForWeekday(Weekday weekday) {
        selectedWeekday = weekday;
        long requestGeneration = ++shiftLoadGeneration;
        shiftListContainer.removeAllViews();
        if (shiftCountBadge != null) {
            shiftCountBadge.setVisibility(View.GONE);
        }
        emptyState.setText(R.string.schedule_loading);
        emptyState.setVisibility(View.VISIBLE);
        subscribedShiftIds.clear();

        shiftRepository.getOpenShiftsByWeekday(weekday, new ResultCallback<List<Shift>>() {
            @Override
            public void onSuccess(List<Shift> shifts) {
                if (!isCurrentShiftLoad(requestGeneration)) {
                    return;
                }
                if (shifts.isEmpty()) {
                    emptyState.setText(R.string.schedule_empty);
                    return;
                }

                AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
                if (currentUser == null) {
                    renderShifts(shifts, null, Collections.emptySet());
                    return;
                }

                String uid = currentUser.getUid();
                shiftRepository.getSubscribedShiftIds(uid, shifts, new ResultCallback<Set<String>>() {
                    @Override
                    public void onSuccess(Set<String> userShiftIds) {
                        if (!isCurrentShiftLoad(requestGeneration)) {
                            return;
                        }
                        subscribedShiftIds.clear();
                        subscribedShiftIds.addAll(userShiftIds);
                        renderShifts(shifts, uid, subscribedShiftIds);
                    }

                    @Override
                    public void onError(Exception error) {
                        if (!isCurrentShiftLoad(requestGeneration)) {
                            return;
                        }
                        AppLogger.e(TAG, "Erro ao verificar inscrições do dia", error);
                        emptyState.setText("Não foi possível verificar as inscrições.");
                        emptyState.setVisibility(View.VISIBLE);
                        showLongToast(FirestoreErrorMapper.toUserMessage(
                                error,
                                "Não foi possível verificar as inscrições. Tente novamente."
                        ));
                    }
                });
            }

            @Override
            public void onError(Exception error) {
                if (!isCurrentShiftLoad(requestGeneration)) {
                    return;
                }
                AppLogger.e(TAG, "Erro ao carregar turnos", error);
                emptyState.setText("Não foi possível carregar os turnos.");
                showLongToast(FirestoreErrorMapper.toUserMessage(
                        error,
                        "Não foi possível consultar os turnos."
                ));
            }
        });
    }

    private void renderShifts(List<Shift> shifts, @Nullable String currentUserId, Set<String> subscribedSet) {
        if (shifts == null || shifts.isEmpty()) {
            shiftListContainer.removeAllViews();
            if (shiftCountBadge != null) {
                shiftCountBadge.setVisibility(View.GONE);
            }
            emptyState.setText(R.string.schedule_empty);
            emptyState.setVisibility(View.VISIBLE);
            return;
        }

        emptyState.setVisibility(View.GONE);
        List<Shift> rendered = shiftCardBinder.bindList(
                shiftListContainer,
                shifts,
                currentUserId,
                subscribedSet,
                this
        );

        if (shiftCountBadge != null) {
            int total = rendered.size();
            shiftCountBadge.setText(total == 1 ? "1 turno" : total + " turnos");
            shiftCountBadge.setVisibility(View.VISIBLE);
        }
    }

    @Override
    public void onSignUpRequested(Shift shift, Button actionButton) {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null) {
            showShortToast("Precisa de iniciar sessão para se inscrever.");
            navigateToLoginClearingTask();
            return;
        }
        String shiftId = shift.getId();
        if (!shift.canUserSignUp(currentUser.getUid(), subscribedShiftIds.contains(shiftId))) {
            if (subscribedShiftIds.contains(shiftId)) {
                showShortToast("Já está inscrito neste turno.");
            }
            return;
        }

        actionButton.setEnabled(false);
        actionButton.setText("A preparar inscrição semanal…");

        userRepository.getProfile(
                currentUser.getUid(),
                currentUser.getEmail(),
                new ResultCallback<UserProfile>() {
            @Override
            public void onSuccess(@Nullable UserProfile profile) {
                String displayName = profile != null && profile.hasDisplayName()
                        ? profile.getDisplayName()
                        : UserProfile.extractFallbackName(
                                currentUser.getDisplayName(),
                                currentUser.getEmail()
                        );
                if (displayName.trim().isEmpty()) {
                    displayName = "Voluntário";
                }
                if (displayName.length() > 120) {
                    displayName = displayName.substring(0, 120);
                }
                createWeeklySignup(shift, actionButton, currentUser, displayName);
            }

            @Override
            public void onError(Exception error) {
                restoreSignupButton(actionButton);
                showLongToast(FirestoreErrorMapper.toUserMessage(
                        error,
                        "Não foi possível preparar a inscrição semanal."
                ));
                AppLogger.e(TAG, "Erro ao carregar o perfil para a inscrição semanal", error);
            }
        });
    }

    private void createWeeklySignup(
            Shift shift,
            Button actionButton,
            AuthenticatedUser currentUser,
            String displayName
    ) {
        String shiftId = shift.getId();
        shiftRepository.signUp(
                shiftId,
                currentUser.getUid(),
                displayName,
                new ResultCallback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        subscribedShiftIds.add(shiftId);
                        showShortToast("Inscrição semanal efetuada com sucesso.");
                        loadShiftsForWeekday(selectedWeekday);
                        refreshCalendarIndicators();
                    }

                    @Override
                    public void onError(Exception error) {
                        restoreSignupButton(actionButton);
                        showLongToast(FirestoreErrorMapper.toUserMessage(
                                error,
                                "Não foi possível concluir a inscrição semanal."
                        ));
                        AppLogger.e(TAG, "Erro ao criar inscrição em turno", error);
                    }
                }
        );
    }

    private void restoreSignupButton(Button actionButton) {
        actionButton.setEnabled(true);
        actionButton.setText("Inscrever-me todas as semanas");
    }

    @Override
    public void onCancelSignUpRequested(Shift shift, Button actionButton) {
        AuthenticatedUser currentUser = getCurrentAuthenticatedUser();
        if (currentUser == null) {
            showShortToast("Precisa de iniciar sessão para cancelar a inscrição.");
            navigateToLoginClearingTask();
            return;
        }

        String shiftId = shift.getId();
        actionButton.setEnabled(false);
        actionButton.setText("A cancelar…");

        shiftRepository.cancelSignUp(shiftId, currentUser.getUid(), new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                subscribedShiftIds.remove(shiftId);
                showShortToast("Inscrição cancelada com sucesso.");
                loadShiftsForWeekday(selectedWeekday);
                refreshCalendarIndicators();
            }

            @Override
            public void onError(Exception error) {
                actionButton.setEnabled(true);
                actionButton.setText("Cancelar inscrição");
                showLongToast(FirestoreErrorMapper.toUserMessage(
                        error,
                        "Não foi possível cancelar a inscrição."
                ));
                AppLogger.e(TAG, "Erro ao cancelar inscrição em turno", error);
            }
        });
    }
}

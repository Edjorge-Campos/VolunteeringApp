package com.edjorge.volunteeringapp.ui.schedule;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.Shift;
import com.edjorge.volunteeringapp.model.UserProfile;
import com.edjorge.volunteeringapp.model.enums.Weekday;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.ShiftRepository;
import com.edjorge.volunteeringapp.repository.UserRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseShiftRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseUserRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirestoreErrorMapper;
import com.edjorge.volunteeringapp.util.AppLogger;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ScheduleViewModel extends ViewModel {

    private static final String TAG = "ScheduleVM";

    public static final class UiState {
        private final boolean loading;
        private final List<Shift> shifts;
        private final Set<String> subscribedShiftIds;
        @Nullable
        private final String currentUserId;
        @Nullable
        private final String statusErrorMessage;
        @Nullable
        private final String busyShiftId;
        private final boolean busyCancelling;

        public UiState(
                boolean loading,
                List<Shift> shifts,
                Set<String> subscribedShiftIds,
                @Nullable String currentUserId,
                @Nullable String statusErrorMessage,
                @Nullable String busyShiftId,
                boolean busyCancelling
        ) {
            this.loading = loading;
            List<Shift> ordered = shifts == null ? new ArrayList<>() : new ArrayList<>(shifts);
            Collections.sort(ordered);
            this.shifts = Collections.unmodifiableList(ordered);
            this.subscribedShiftIds = subscribedShiftIds == null
                    ? Collections.emptySet()
                    : Collections.unmodifiableSet(new HashSet<>(subscribedShiftIds));
            this.currentUserId = currentUserId;
            this.statusErrorMessage = statusErrorMessage;
            this.busyShiftId = busyShiftId;
            this.busyCancelling = busyCancelling;
        }

        public boolean isLoading() {
            return loading;
        }

        public List<Shift> getShifts() {
            return shifts;
        }

        public Set<String> getSubscribedShiftIds() {
            return subscribedShiftIds;
        }

        @Nullable
        public String getCurrentUserId() {
            return currentUserId;
        }

        @Nullable
        public String getStatusErrorMessage() {
            return statusErrorMessage;
        }

        @Nullable
        public String getBusyShiftId() {
            return busyShiftId;
        }

        public boolean isBusyCancelling() {
            return busyCancelling;
        }
    }

    public static final class CalendarIndicators {
        private final Set<Integer> openWeekdays;
        private final Set<Integer> subscribedWeekdays;
        private final List<Shift> allOpenShifts;
        private final Set<String> subscribedShiftIds;
        private final boolean syncedWithUser;

        public CalendarIndicators(
                Set<Integer> openWeekdays,
                Set<Integer> subscribedWeekdays,
                List<Shift> allOpenShifts,
                Set<String> subscribedShiftIds,
                boolean syncedWithUser
        ) {
            this.openWeekdays = Collections.unmodifiableSet(new HashSet<>(openWeekdays));
            this.subscribedWeekdays = Collections.unmodifiableSet(new HashSet<>(subscribedWeekdays));
            this.allOpenShifts = allOpenShifts == null
                    ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(allOpenShifts));
            this.subscribedShiftIds = subscribedShiftIds == null
                    ? Collections.emptySet()
                    : Collections.unmodifiableSet(new HashSet<>(subscribedShiftIds));
            this.syncedWithUser = syncedWithUser;
        }

        public Set<Integer> getOpenWeekdays() {
            return openWeekdays;
        }

        public Set<Integer> getSubscribedWeekdays() {
            return subscribedWeekdays;
        }

        public List<Shift> getAllOpenShifts() {
            return allOpenShifts;
        }

        public Set<String> getSubscribedShiftIds() {
            return subscribedShiftIds;
        }

        public boolean isSyncedWithUser() {
            return syncedWithUser;
        }
    }

    public static final class ToastEvent {
        private final String message;
        private final boolean longDuration;

        public ToastEvent(String message, boolean longDuration) {
            this.message = message;
            this.longDuration = longDuration;
        }

        public String getMessage() {
            return message;
        }

        public boolean isLongDuration() {
            return longDuration;
        }
    }

    private final ShiftRepository shiftRepository;
    private final UserRepository userRepository;

    private final MutableLiveData<UiState> uiState = new MutableLiveData<>(
            new UiState(true, Collections.emptyList(), Collections.emptySet(), null, null, null, false)
    );
    private final MutableLiveData<CalendarIndicators> calendarIndicators = new MutableLiveData<>();
    private final MutableLiveData<ToastEvent> toastEvent = new MutableLiveData<>();

    private int selectedYear;
    private int selectedMonth;
    private int selectedDay;
    private Weekday selectedWeekday;
    private boolean initialized = false;
    private long shiftLoadGeneration = 0L;
    private long calendarRefreshGeneration = 0L;

    public ScheduleViewModel() {
        this(new FirebaseShiftRepository(), new FirebaseUserRepository());
    }

    public ScheduleViewModel(ShiftRepository shiftRepository, UserRepository userRepository) {
        this.shiftRepository = shiftRepository;
        this.userRepository = userRepository;
        Calendar today = Calendar.getInstance();
        this.selectedYear = today.get(Calendar.YEAR);
        this.selectedMonth = today.get(Calendar.MONTH);
        this.selectedDay = today.get(Calendar.DAY_OF_MONTH);
        this.selectedWeekday = Weekday.fromCalendar(today);
    }

    public LiveData<UiState> getUiState() {
        return uiState;
    }

    public LiveData<CalendarIndicators> getCalendarIndicators() {
        return calendarIndicators;
    }

    public LiveData<ToastEvent> getToastEvent() {
        return toastEvent;
    }

    public void consumeToastEvent() {
        toastEvent.setValue(null);
    }

    public int getSelectedYear() {
        return selectedYear;
    }

    public int getSelectedMonth() {
        return selectedMonth;
    }

    public int getSelectedDay() {
        return selectedDay;
    }

    public void initialize(@Nullable AuthenticatedUser currentUser) {
        if (initialized) {
            return;
        }
        initialized = true;
        refresh(currentUser);
    }

    public void selectDate(int year, int month, int dayOfMonth, @Nullable AuthenticatedUser currentUser) {
        selectedYear = year;
        selectedMonth = month;
        selectedDay = dayOfMonth;
        selectedWeekday = Weekday.fromDate(year, month, dayOfMonth);
        loadShiftsForWeekday(selectedWeekday, currentUser);
    }

    public void refresh(@Nullable AuthenticatedUser currentUser) {
        loadShiftsForWeekday(selectedWeekday, currentUser);
        refreshCalendarIndicators(currentUser);
    }

    public void signUp(Shift shift, AuthenticatedUser currentUser) {
        UiState current = uiState.getValue();
        Set<String> subscribed = current != null ? current.getSubscribedShiftIds() : Collections.emptySet();
        String shiftId = shift.getId();
        if (!shift.canUserSignUp(currentUser.getUid(), subscribed.contains(shiftId))) {
            if (subscribed.contains(shiftId)) {
                toastEvent.setValue(new ToastEvent("Já está inscrito neste turno.", false));
            }
            return;
        }

        setBusyState(shiftId, false);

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
                        createWeeklySignup(shiftId, currentUser, displayName);
                    }

                    @Override
                    public void onError(Exception error) {
                        clearBusyState();
                        toastEvent.setValue(new ToastEvent(
                                FirestoreErrorMapper.toUserMessage(
                                        error,
                                        "Não foi possível preparar a inscrição semanal."
                                ),
                                true
                        ));
                        AppLogger.e(TAG, "Erro ao carregar o perfil para a inscrição semanal", error);
                    }
                }
        );
    }

    public void cancelSignUp(Shift shift, AuthenticatedUser currentUser) {
        String shiftId = shift.getId();
        setBusyState(shiftId, true);

        shiftRepository.cancelSignUp(shiftId, currentUser.getUid(), new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                toastEvent.setValue(new ToastEvent("Inscrição cancelada com sucesso.", false));
                refresh(currentUser);
            }

            @Override
            public void onError(Exception error) {
                clearBusyState();
                toastEvent.setValue(new ToastEvent(
                        FirestoreErrorMapper.toUserMessage(
                                error,
                                "Não foi possível cancelar a inscrição."
                        ),
                        true
                ));
                AppLogger.e(TAG, "Erro ao cancelar inscrição em turno", error);
            }
        });
    }

    private void createWeeklySignup(String shiftId, AuthenticatedUser currentUser, String displayName) {
        shiftRepository.signUp(
                shiftId,
                currentUser.getUid(),
                displayName,
                new ResultCallback<Void>() {
                    @Override
                    public void onSuccess(Void result) {
                        toastEvent.setValue(new ToastEvent("Inscrição semanal efetuada com sucesso.", false));
                        refresh(currentUser);
                    }

                    @Override
                    public void onError(Exception error) {
                        clearBusyState();
                        toastEvent.setValue(new ToastEvent(
                                FirestoreErrorMapper.toUserMessage(
                                        error,
                                        "Não foi possível concluir a inscrição semanal."
                                ),
                                true
                        ));
                        AppLogger.e(TAG, "Erro ao criar inscrição em turno", error);
                    }
                }
        );
    }

    private void loadShiftsForWeekday(Weekday weekday, @Nullable AuthenticatedUser currentUser) {
        long generation = ++shiftLoadGeneration;
        String uid = currentUser != null ? currentUser.getUid() : null;
        uiState.setValue(new UiState(true, Collections.emptyList(), Collections.emptySet(), uid, null, null, false));

        shiftRepository.getOpenShiftsByWeekday(weekday, new ResultCallback<List<Shift>>() {
            @Override
            public void onSuccess(List<Shift> shifts) {
                if (generation != shiftLoadGeneration) {
                    return;
                }
                if (shifts.isEmpty() || uid == null) {
                    uiState.setValue(new UiState(false, shifts, Collections.emptySet(), uid, null, null, false));
                    return;
                }

                shiftRepository.getSubscribedShiftIds(uid, shifts, new ResultCallback<Set<String>>() {
                    @Override
                    public void onSuccess(Set<String> userShiftIds) {
                        if (generation != shiftLoadGeneration) {
                            return;
                        }
                        uiState.setValue(new UiState(false, shifts, userShiftIds, uid, null, null, false));
                    }

                    @Override
                    public void onError(Exception error) {
                        if (generation != shiftLoadGeneration) {
                            return;
                        }
                        AppLogger.e(TAG, "Erro ao verificar inscrições do dia", error);
                        uiState.setValue(new UiState(
                                false,
                                Collections.emptyList(),
                                Collections.emptySet(),
                                uid,
                                "Não foi possível verificar as inscrições.",
                                null,
                                false
                        ));
                        toastEvent.setValue(new ToastEvent(
                                FirestoreErrorMapper.toUserMessage(
                                        error,
                                        "Não foi possível verificar as inscrições. Tente novamente."
                                ),
                                true
                        ));
                    }
                });
            }

            @Override
            public void onError(Exception error) {
                if (generation != shiftLoadGeneration) {
                    return;
                }
                AppLogger.e(TAG, "Erro ao carregar turnos", error);
                uiState.setValue(new UiState(
                        false,
                        Collections.emptyList(),
                        Collections.emptySet(),
                        uid,
                        "Não foi possível carregar os turnos.",
                        null,
                        false
                ));
                toastEvent.setValue(new ToastEvent(
                        FirestoreErrorMapper.toUserMessage(error, "Não foi possível consultar os turnos."),
                        true
                ));
            }
        });
    }

    private void refreshCalendarIndicators(@Nullable AuthenticatedUser currentUser) {
        long generation = ++calendarRefreshGeneration;
        shiftRepository.getAllOpenShifts(new ResultCallback<List<Shift>>() {
            @Override
            public void onSuccess(List<Shift> allOpenShifts) {
                if (generation != calendarRefreshGeneration) {
                    return;
                }
                Set<Integer> openWeekdays = extractValidWeekdays(allOpenShifts);
                if (currentUser == null || allOpenShifts.isEmpty()) {
                    boolean synced = currentUser != null && allOpenShifts.isEmpty();
                    calendarIndicators.setValue(new CalendarIndicators(
                            openWeekdays,
                            Collections.emptySet(),
                            allOpenShifts,
                            Collections.emptySet(),
                            synced
                    ));
                    return;
                }

                shiftRepository.getSubscribedShiftIds(
                        currentUser.getUid(),
                        allOpenShifts,
                        new ResultCallback<Set<String>>() {
                            @Override
                            public void onSuccess(Set<String> subscribedIds) {
                                if (generation != calendarRefreshGeneration) {
                                    return;
                                }
                                Set<Integer> subscribedWeekdays = new HashSet<>();
                                for (Shift shift : allOpenShifts) {
                                    if (subscribedIds.contains(shift.getId())
                                            && Weekday.isValidFirestoreValue(shift.getDiaDaSemana())) {
                                        subscribedWeekdays.add(shift.getDiaDaSemana());
                                    }
                                }
                                calendarIndicators.setValue(new CalendarIndicators(
                                        openWeekdays,
                                        subscribedWeekdays,
                                        allOpenShifts,
                                        subscribedIds,
                                        true
                                ));
                            }

                            @Override
                            public void onError(Exception error) {
                                if (generation == calendarRefreshGeneration) {
                                    calendarIndicators.setValue(new CalendarIndicators(
                                            openWeekdays,
                                            Collections.emptySet(),
                                            allOpenShifts,
                                            Collections.emptySet(),
                                            false
                                    ));
                                }
                            }
                        }
                );
            }

            @Override
            public void onError(Exception error) {
                if (generation == calendarRefreshGeneration) {
                    AppLogger.w(TAG, "Não foi possível carregar indicadores mensais", error);
                }
            }
        });
    }

    private void setBusyState(String shiftId, boolean cancelling) {
        UiState current = uiState.getValue();
        if (current == null) {
            return;
        }
        uiState.setValue(new UiState(
                current.isLoading(),
                current.getShifts(),
                current.getSubscribedShiftIds(),
                current.getCurrentUserId(),
                current.getStatusErrorMessage(),
                shiftId,
                cancelling
        ));
    }

    private void clearBusyState() {
        UiState current = uiState.getValue();
        if (current == null) {
            return;
        }
        uiState.setValue(new UiState(
                current.isLoading(),
                current.getShifts(),
                current.getSubscribedShiftIds(),
                current.getCurrentUserId(),
                current.getStatusErrorMessage(),
                null,
                false
        ));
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
}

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
import com.edjorge.volunteeringapp.util.DateFormatUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class ScheduleViewModel extends ViewModel {

    private static final String TAG = "ScheduleVM";

    public enum BusyAction {
        NONE,
        SIGNING_UP,
        SKIPPING_DATE,
        RESTORING_DATE,
        CANCELLING_ALL
    }

    public static final class UiState {
        private final boolean loading;
        private final List<Shift> shifts;
        private final Set<String> subscribedShiftIds;
        private final Set<String> skippedShiftIds;
        private final String selectedDateShortLabel;
        @Nullable
        private final String currentUserId;
        @Nullable
        private final String statusErrorMessage;
        @Nullable
        private final String busyShiftId;
        private final BusyAction busyAction;

        public UiState(
                boolean loading,
                List<Shift> shifts,
                Set<String> subscribedShiftIds,
                Set<String> skippedShiftIds,
                String selectedDateShortLabel,
                @Nullable String currentUserId,
                @Nullable String statusErrorMessage,
                @Nullable String busyShiftId,
                BusyAction busyAction
        ) {
            this.loading = loading;
            List<Shift> ordered = shifts == null ? new ArrayList<>() : new ArrayList<>(shifts);
            Collections.sort(ordered);
            this.shifts = Collections.unmodifiableList(ordered);
            this.subscribedShiftIds = subscribedShiftIds == null
                    ? Collections.emptySet()
                    : Collections.unmodifiableSet(new HashSet<>(subscribedShiftIds));
            this.skippedShiftIds = skippedShiftIds == null
                    ? Collections.emptySet()
                    : Collections.unmodifiableSet(new HashSet<>(skippedShiftIds));
            this.selectedDateShortLabel = selectedDateShortLabel == null ? "" : selectedDateShortLabel;
            this.currentUserId = currentUserId;
            this.statusErrorMessage = statusErrorMessage;
            this.busyShiftId = busyShiftId;
            this.busyAction = busyAction == null ? BusyAction.NONE : busyAction;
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

        public Set<String> getSkippedShiftIds() {
            return skippedShiftIds;
        }

        public String getSelectedDateShortLabel() {
            return selectedDateShortLabel;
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

        public BusyAction getBusyAction() {
            return busyAction;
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

    public static final class SkipReminderSyncEvent {
        private final String isoDate;
        private final String shiftId;
        private final boolean skipped;

        public SkipReminderSyncEvent(String isoDate, String shiftId, boolean skipped) {
            this.isoDate = isoDate;
            this.shiftId = shiftId;
            this.skipped = skipped;
        }

        public String getIsoDate() {
            return isoDate;
        }

        public String getShiftId() {
            return shiftId;
        }

        public boolean isSkipped() {
            return skipped;
        }
    }

    private final ShiftRepository shiftRepository;
    private final UserRepository userRepository;

    private final MutableLiveData<UiState> uiState = new MutableLiveData<>();
    private final MutableLiveData<CalendarIndicators> calendarIndicators = new MutableLiveData<>();
    private final MutableLiveData<ToastEvent> toastEvent = new MutableLiveData<>();
    private final MutableLiveData<SkipReminderSyncEvent> skipReminderSyncEvent = new MutableLiveData<>();

    private int selectedYear;
    private int selectedMonth;
    private int selectedDay;
    private Weekday selectedWeekday;
    private String selectedIsoDate;
    private String selectedDateShortLabel;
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
        this.selectedIsoDate = DateFormatUtils.formatIsoDate(selectedYear, selectedMonth, selectedDay);
        this.selectedDateShortLabel = DateFormatUtils.formatDayMonth(selectedDay, selectedMonth + 1);
        this.uiState.setValue(new UiState(
                true,
                Collections.emptyList(),
                Collections.emptySet(),
                Collections.emptySet(),
                selectedDateShortLabel,
                null,
                null,
                null,
                BusyAction.NONE
        ));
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

    public LiveData<SkipReminderSyncEvent> getSkipReminderSyncEvent() {
        return skipReminderSyncEvent;
    }

    public void consumeToastEvent() {
        toastEvent.setValue(null);
    }

    public void consumeSkipReminderSyncEvent() {
        skipReminderSyncEvent.setValue(null);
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

    public String getSelectedIsoDate() {
        return selectedIsoDate;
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
        selectedIsoDate = DateFormatUtils.formatIsoDate(year, month, dayOfMonth);
        selectedDateShortLabel = DateFormatUtils.formatDayMonth(dayOfMonth, month + 1);
        loadShiftsForWeekday(selectedWeekday, selectedIsoDate, currentUser);
    }

    public void refresh(@Nullable AuthenticatedUser currentUser) {
        loadShiftsForWeekday(selectedWeekday, selectedIsoDate, currentUser);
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

        setBusyState(shiftId, BusyAction.SIGNING_UP);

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

    public void skipShiftForSelectedDate(Shift shift, AuthenticatedUser currentUser) {
        String shiftId = shift.getId();
        String dateIso = selectedIsoDate;
        setBusyState(shiftId, BusyAction.SKIPPING_DATE);

        shiftRepository.skipShiftForDate(shiftId, currentUser.getUid(), dateIso, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                skipReminderSyncEvent.setValue(new SkipReminderSyncEvent(dateIso, shiftId, true));
                toastEvent.setValue(new ToastEvent(
                        "Marcado como ausente apenas no dia " + selectedDateShortLabel + ".",
                        false
                ));
                refresh(currentUser);
            }

            @Override
            public void onError(Exception error) {
                clearBusyState();
                toastEvent.setValue(new ToastEvent(
                        FirestoreErrorMapper.toUserMessage(
                                error,
                                "Não foi possível marcar ausência neste dia."
                        ),
                        true
                ));
                AppLogger.e(TAG, "Erro ao marcar ausência pontual no turno", error);
            }
        });
    }

    public void undoSkipShiftForSelectedDate(Shift shift, AuthenticatedUser currentUser) {
        String shiftId = shift.getId();
        String dateIso = selectedIsoDate;
        setBusyState(shiftId, BusyAction.RESTORING_DATE);

        shiftRepository.undoSkipShiftForDate(shiftId, currentUser.getUid(), dateIso, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                skipReminderSyncEvent.setValue(new SkipReminderSyncEvent(dateIso, shiftId, false));
                toastEvent.setValue(new ToastEvent(
                        "Participação reposta para o dia " + selectedDateShortLabel + ".",
                        false
                ));
                refresh(currentUser);
            }

            @Override
            public void onError(Exception error) {
                clearBusyState();
                toastEvent.setValue(new ToastEvent(
                        FirestoreErrorMapper.toUserMessage(
                                error,
                                "Não foi possível repor a participação neste dia."
                        ),
                        true
                ));
                AppLogger.e(TAG, "Erro ao repor participação pontual no turno", error);
            }
        });
    }

    public void cancelSignUp(Shift shift, AuthenticatedUser currentUser) {
        String shiftId = shift.getId();
        setBusyState(shiftId, BusyAction.CANCELLING_ALL);

        shiftRepository.cancelSignUp(shiftId, currentUser.getUid(), new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                toastEvent.setValue(new ToastEvent("Inscrição semanal cancelada.", false));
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

    private void loadShiftsForWeekday(
            Weekday weekday,
            String isoDate,
            @Nullable AuthenticatedUser currentUser
    ) {
        long generation = ++shiftLoadGeneration;
        String uid = currentUser != null ? currentUser.getUid() : null;
        String shortLabel = selectedDateShortLabel;
        uiState.setValue(new UiState(
                true,
                Collections.emptyList(),
                Collections.emptySet(),
                Collections.emptySet(),
                shortLabel,
                uid,
                null,
                null,
                BusyAction.NONE
        ));

        shiftRepository.getOpenShiftsByWeekday(weekday, new ResultCallback<List<Shift>>() {
            @Override
            public void onSuccess(List<Shift> shifts) {
                if (generation != shiftLoadGeneration) {
                    return;
                }
                if (shifts.isEmpty() || uid == null) {
                    uiState.setValue(new UiState(
                            false,
                            shifts,
                            Collections.emptySet(),
                            Collections.emptySet(),
                            shortLabel,
                            uid,
                            null,
                            null,
                            BusyAction.NONE
                    ));
                    return;
                }

                shiftRepository.getSubscribedShiftIds(uid, shifts, new ResultCallback<Set<String>>() {
                    @Override
                    public void onSuccess(Set<String> userShiftIds) {
                        if (generation != shiftLoadGeneration) {
                            return;
                        }
                        if (userShiftIds.isEmpty()) {
                            uiState.setValue(new UiState(
                                    false,
                                    shifts,
                                    Collections.emptySet(),
                                    Collections.emptySet(),
                                    shortLabel,
                                    uid,
                                    null,
                                    null,
                                    BusyAction.NONE
                            ));
                            return;
                        }

                        shiftRepository.getSkippedShiftIdsForDate(
                                uid,
                                isoDate,
                                shifts,
                                new ResultCallback<Set<String>>() {
                                    @Override
                                    public void onSuccess(Set<String> skippedIds) {
                                        if (generation != shiftLoadGeneration) {
                                            return;
                                        }
                                        uiState.setValue(new UiState(
                                                false,
                                                shifts,
                                                userShiftIds,
                                                skippedIds,
                                                shortLabel,
                                                uid,
                                                null,
                                                null,
                                                BusyAction.NONE
                                        ));
                                    }

                                    @Override
                                    public void onError(Exception error) {
                                        if (generation != shiftLoadGeneration) {
                                            return;
                                        }
                                        AppLogger.w(TAG, "Erro ao verificar ausências pontuais", error);
                                        uiState.setValue(new UiState(
                                                false,
                                                shifts,
                                                userShiftIds,
                                                Collections.emptySet(),
                                                shortLabel,
                                                uid,
                                                null,
                                                null,
                                                BusyAction.NONE
                                        ));
                                    }
                                }
                        );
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
                                Collections.emptySet(),
                                shortLabel,
                                uid,
                                "Não foi possível verificar as inscrições.",
                                null,
                                BusyAction.NONE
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
                        Collections.emptySet(),
                        shortLabel,
                        uid,
                        "Não foi possível carregar os turnos.",
                        null,
                        BusyAction.NONE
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

    private void setBusyState(String shiftId, BusyAction action) {
        UiState current = uiState.getValue();
        if (current == null) {
            return;
        }
        uiState.setValue(new UiState(
                current.isLoading(),
                current.getShifts(),
                current.getSubscribedShiftIds(),
                current.getSkippedShiftIds(),
                current.getSelectedDateShortLabel(),
                current.getCurrentUserId(),
                current.getStatusErrorMessage(),
                shiftId,
                action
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
                current.getSkippedShiftIds(),
                current.getSelectedDateShortLabel(),
                current.getCurrentUserId(),
                current.getStatusErrorMessage(),
                null,
                BusyAction.NONE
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

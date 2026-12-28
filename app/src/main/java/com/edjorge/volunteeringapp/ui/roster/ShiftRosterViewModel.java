package com.edjorge.volunteeringapp.ui.roster;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.edjorge.volunteeringapp.model.Shift;
import com.edjorge.volunteeringapp.model.ShiftSignup;
import com.edjorge.volunteeringapp.model.enums.ShiftStatus;
import com.edjorge.volunteeringapp.model.enums.UserRole;
import com.edjorge.volunteeringapp.model.enums.Weekday;
import com.edjorge.volunteeringapp.repository.AuthRepository;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.ShiftRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseAuthRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseShiftRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirestoreErrorMapper;
import com.edjorge.volunteeringapp.util.AppLogger;
import com.edjorge.volunteeringapp.util.DateFormatUtils;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Set;

public class ShiftRosterViewModel extends ViewModel {

    private static final String TAG = "ShiftRosterVM";

    public enum Status {
        CHECKING_ACCESS,
        ACCESS_DENIED,
        LOADING,
        EMPTY,
        READY,
        ERROR
    }

    public static final class RosterItem {
        private final Shift shift;
        private final boolean loadingSignups;
        private final List<ShiftSignup> confirmedSignups;
        private final List<ShiftSignup> absentSignups;
        @Nullable
        private final String errorMessage;

        public RosterItem(
                Shift shift,
                boolean loadingSignups,
                List<ShiftSignup> confirmedSignups,
                List<ShiftSignup> absentSignups,
                @Nullable String errorMessage
        ) {
            this.shift = shift;
            this.loadingSignups = loadingSignups;
            this.confirmedSignups = confirmedSignups == null
                    ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(confirmedSignups));
            this.absentSignups = absentSignups == null
                    ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(absentSignups));
            this.errorMessage = errorMessage;
        }

        public Shift getShift() {
            return shift;
        }

        public boolean isLoadingSignups() {
            return loadingSignups;
        }

        public List<ShiftSignup> getConfirmedSignups() {
            return confirmedSignups;
        }

        public List<ShiftSignup> getAbsentSignups() {
            return absentSignups;
        }

        @Nullable
        public String getErrorMessage() {
            return errorMessage;
        }
    }

    public static final class UiState {
        private final Status status;
        private final List<RosterItem> items;
        @Nullable
        private final String errorMessage;

        public UiState(Status status, List<RosterItem> items, @Nullable String errorMessage) {
            this.status = status;
            this.items = items == null
                    ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(items));
            this.errorMessage = errorMessage;
        }

        public Status getStatus() {
            return status;
        }

        public List<RosterItem> getItems() {
            return items;
        }

        @Nullable
        public String getErrorMessage() {
            return errorMessage;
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

    private final AuthRepository authRepository;
    private final ShiftRepository shiftRepository;
    private final MutableLiveData<UiState> uiState = new MutableLiveData<>(
            new UiState(Status.CHECKING_ACCESS, Collections.emptyList(), null)
    );
    private final MutableLiveData<ToastEvent> toastEvent = new MutableLiveData<>();

    private int selectedYear;
    private int selectedMonth;
    private int selectedDay;
    private Weekday selectedWeekday;
    private String selectedIsoDate;
    private boolean accessVerified = false;
    private boolean verificationStarted = false;
    private long loadGeneration = 0L;

    public ShiftRosterViewModel() {
        this(new FirebaseAuthRepository(), new FirebaseShiftRepository());
    }

    public ShiftRosterViewModel(AuthRepository authRepository, ShiftRepository shiftRepository) {
        this.authRepository = authRepository;
        this.shiftRepository = shiftRepository;
        Calendar today = Calendar.getInstance();
        this.selectedYear = today.get(Calendar.YEAR);
        this.selectedMonth = today.get(Calendar.MONTH);
        this.selectedDay = today.get(Calendar.DAY_OF_MONTH);
        this.selectedWeekday = Weekday.fromCalendar(today);
        this.selectedIsoDate = DateFormatUtils.formatIsoDate(selectedYear, selectedMonth, selectedDay);
    }

    public LiveData<UiState> getUiState() {
        return uiState;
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

    public Weekday getSelectedWeekday() {
        return selectedWeekday;
    }

    public String getFormattedSelectedDate() {
        return selectedWeekday.getDisplayName() + " · "
                + DateFormatUtils.formatDisplayDate(selectedYear, selectedMonth, selectedDay);
    }

    public void initialize() {
        if (verificationStarted) {
            return;
        }
        verificationStarted = true;
        uiState.setValue(new UiState(Status.CHECKING_ACCESS, Collections.emptyList(), null));

        authRepository.resolveCurrentUserRole(new ResultCallback<UserRole>() {
            @Override
            public void onSuccess(UserRole role) {
                if (role == null || !role.isAdmin()) {
                    uiState.setValue(new UiState(Status.ACCESS_DENIED, Collections.emptyList(), null));
                    return;
                }
                accessVerified = true;
                loadRoster(selectedWeekday, selectedIsoDate);
            }

            @Override
            public void onError(Exception error) {
                verificationStarted = false;
                AppLogger.e(TAG, "Não foi possível validar acesso à lista de inscritos", error);
                String msg = FirestoreErrorMapper.toUserMessage(
                        error,
                        "Não foi possível carregar a lista de inscritos."
                );
                uiState.setValue(new UiState(Status.ERROR, Collections.emptyList(), msg));
            }
        });
    }

    public void selectDate(int year, int month, int dayOfMonth) {
        selectedYear = year;
        selectedMonth = month;
        selectedDay = dayOfMonth;
        selectedWeekday = Weekday.fromDate(year, month, dayOfMonth);
        selectedIsoDate = DateFormatUtils.formatIsoDate(year, month, dayOfMonth);
        if (accessVerified) {
            loadRoster(selectedWeekday, selectedIsoDate);
        }
    }

    public void refresh() {
        if (accessVerified) {
            loadRoster(selectedWeekday, selectedIsoDate);
        }
    }

    public void createShift(Weekday weekday, String inicio, ShiftStatus status) {
        shiftRepository.createShift(weekday, inicio, status, new ResultCallback<String>() {
            @Override
            public void onSuccess(String shiftId) {
                toastEvent.setValue(new ToastEvent("Turno criado com sucesso.", false));
                if (weekday == selectedWeekday) {
                    loadRoster(selectedWeekday, selectedIsoDate);
                }
            }

            @Override
            public void onError(Exception error) {
                toastEvent.setValue(new ToastEvent(
                        FirestoreErrorMapper.toUserMessage(error, "Não foi possível criar o turno."),
                        true
                ));
            }
        });
    }

    public void updateShiftStatus(Shift shift, ShiftStatus newStatus) {
        shiftRepository.updateShiftStatus(shift.getId(), newStatus, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                toastEvent.setValue(new ToastEvent("Estado do turno atualizado.", false));
                loadRoster(selectedWeekday, selectedIsoDate);
            }

            @Override
            public void onError(Exception error) {
                toastEvent.setValue(new ToastEvent(
                        FirestoreErrorMapper.toUserMessage(error, "Não foi possível atualizar o estado."),
                        true
                ));
            }
        });
    }

    public void deleteShift(Shift shift) {
        shiftRepository.deleteShift(shift.getId(), new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                toastEvent.setValue(new ToastEvent("Turno eliminado.", false));
                loadRoster(selectedWeekday, selectedIsoDate);
            }

            @Override
            public void onError(Exception error) {
                toastEvent.setValue(new ToastEvent(
                        FirestoreErrorMapper.toUserMessage(error, "Não foi possível eliminar o turno."),
                        true
                ));
            }
        });
    }

    private void loadRoster(Weekday weekday, String isoDate) {
        long generation = ++loadGeneration;
        uiState.setValue(new UiState(Status.LOADING, Collections.emptyList(), null));

        shiftRepository.getShiftsByWeekday(weekday, new ResultCallback<List<Shift>>() {
            @Override
            public void onSuccess(List<Shift> shifts) {
                if (generation != loadGeneration) {
                    return;
                }
                if (shifts == null || shifts.isEmpty()) {
                    uiState.setValue(new UiState(Status.EMPTY, Collections.emptyList(), null));
                    return;
                }

                List<RosterItem> currentItems = new ArrayList<>(shifts.size());
                for (Shift shift : shifts) {
                    currentItems.add(new RosterItem(
                            shift,
                            true,
                            Collections.emptyList(),
                            Collections.emptyList(),
                            null
                    ));
                }
                uiState.setValue(new UiState(Status.READY, currentItems, null));

                for (int i = 0; i < shifts.size(); i++) {
                    final int index = i;
                    final Shift shift = shifts.get(i);
                    loadSignupsAndAbsences(shift, index, currentItems, isoDate, generation);
                }
            }

            @Override
            public void onError(Exception error) {
                if (generation != loadGeneration) {
                    return;
                }
                AppLogger.e(TAG, "Erro ao carregar turnos para a lista de inscritos", error);
                String msg = FirestoreErrorMapper.toUserMessage(
                        error,
                        "Não foi possível carregar a lista de inscritos."
                );
                uiState.setValue(new UiState(Status.ERROR, Collections.emptyList(), msg));
            }
        });
    }

    private void loadSignupsAndAbsences(
            Shift shift,
            int index,
            List<RosterItem> items,
            String isoDate,
            long generation
    ) {
        shiftRepository.getShiftSignups(shift.getId(), new ResultCallback<List<ShiftSignup>>() {
            @Override
            public void onSuccess(List<ShiftSignup> signups) {
                if (generation != loadGeneration) {
                    return;
                }
                shiftRepository.getShiftAbsencesForDate(
                        shift.getId(),
                        isoDate,
                        new ResultCallback<Set<String>>() {
                            @Override
                            public void onSuccess(Set<String> absentUserIds) {
                                if (generation != loadGeneration) {
                                    return;
                                }
                                publishPartitionedItem(shift, index, items, signups, absentUserIds);
                            }

                            @Override
                            public void onError(Exception error) {
                                if (generation != loadGeneration) {
                                    return;
                                }
                                AppLogger.w(TAG, "Erro ao consultar ausências do turno " + shift.getId(), error);
                                publishPartitionedItem(
                                        shift,
                                        index,
                                        items,
                                        signups,
                                        Collections.emptySet()
                                );
                            }
                        }
                );
            }

            @Override
            public void onError(Exception error) {
                if (generation != loadGeneration) {
                    return;
                }
                AppLogger.e(TAG, "Erro ao consultar inscritos do turno " + shift.getId(), error);
                String msg = FirestoreErrorMapper.toUserMessage(
                        error,
                        "Não foi possível carregar os inscritos deste turno."
                );
                items.set(index, new RosterItem(
                        shift,
                        false,
                        Collections.emptyList(),
                        Collections.emptyList(),
                        msg
                ));
                uiState.setValue(new UiState(Status.READY, items, null));
            }
        });
    }

    private void publishPartitionedItem(
            Shift shift,
            int index,
            List<RosterItem> items,
            List<ShiftSignup> signups,
            Set<String> absentUserIds
    ) {
        List<ShiftSignup> confirmed = new ArrayList<>();
        List<ShiftSignup> absent = new ArrayList<>();
        if (signups != null) {
            for (ShiftSignup signup : signups) {
                String uid = signup.getUserId() == null ? "" : signup.getUserId().trim();
                if (!uid.isEmpty() && absentUserIds != null && absentUserIds.contains(uid)) {
                    absent.add(signup);
                } else {
                    confirmed.add(signup);
                }
            }
        }
        items.set(index, new RosterItem(shift, false, confirmed, absent, null));
        uiState.setValue(new UiState(Status.READY, items, null));
    }
}

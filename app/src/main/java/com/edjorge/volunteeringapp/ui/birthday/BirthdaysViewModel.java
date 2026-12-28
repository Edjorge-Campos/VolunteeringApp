package com.edjorge.volunteeringapp.ui.birthday;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.edjorge.volunteeringapp.domain.BirthdayValidator;
import com.edjorge.volunteeringapp.model.Birthday;
import com.edjorge.volunteeringapp.model.WhatsAppBotStatus;
import com.edjorge.volunteeringapp.model.WhatsAppExecutionLog;
import com.edjorge.volunteeringapp.model.enums.BirthdayStatus;
import com.edjorge.volunteeringapp.model.enums.UserRole;
import com.edjorge.volunteeringapp.repository.AuthRepository;
import com.edjorge.volunteeringapp.repository.BirthdayRepository;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.WhatsAppConfigRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseAuthRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseBirthdayRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseWhatsAppConfigRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirestoreErrorMapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class BirthdaysViewModel extends ViewModel {

    public static final class UiState {
        private final boolean loading;
        private final boolean savingNew;
        private final List<Birthday> birthdays;
        private final UserRole userRole;
        @Nullable
        private final String errorMessage;
        @Nullable
        private final String busyBirthdayId;

        public UiState(
                boolean loading,
                boolean savingNew,
                List<Birthday> birthdays,
                UserRole userRole,
                @Nullable String errorMessage,
                @Nullable String busyBirthdayId
        ) {
            this.loading = loading;
            this.savingNew = savingNew;
            this.birthdays = birthdays == null
                    ? Collections.emptyList()
                    : Collections.unmodifiableList(new ArrayList<>(birthdays));
            this.userRole = userRole == null ? UserRole.VOLUNTEER : userRole;
            this.errorMessage = errorMessage;
            this.busyBirthdayId = busyBirthdayId;
        }

        public boolean isLoading() {
            return loading;
        }

        public boolean isSavingNew() {
            return savingNew;
        }

        public List<Birthday> getBirthdays() {
            return birthdays;
        }

        public UserRole getUserRole() {
            return userRole;
        }

        @Nullable
        public String getErrorMessage() {
            return errorMessage;
        }

        @Nullable
        public String getBusyBirthdayId() {
            return busyBirthdayId;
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
    private final BirthdayRepository birthdayRepository;
    private final WhatsAppConfigRepository whatsAppConfigRepository;

    private final MutableLiveData<UiState> uiState = new MutableLiveData<>(
            new UiState(true, false, Collections.emptyList(), UserRole.VOLUNTEER, null, null)
    );
    private final MutableLiveData<WhatsAppBotStatus> whatsappStatus =
            new MutableLiveData<>(WhatsAppBotStatus.offline());
    private final MutableLiveData<WhatsAppExecutionLog> latestExecutionLog = new MutableLiveData<>();
    private final MutableLiveData<ToastEvent> toastEvent = new MutableLiveData<>();
    private final MutableLiveData<Boolean> clearFormEvent = new MutableLiveData<>(false);

    private WhatsAppConfigRepository.ListenerHandle whatsappStatusListener;
    private boolean initialized = false;
    private UserRole currentUserRole = UserRole.VOLUNTEER;

    public BirthdaysViewModel() {
        this(
                new FirebaseAuthRepository(),
                new FirebaseBirthdayRepository(),
                new FirebaseWhatsAppConfigRepository()
        );
    }

    public BirthdaysViewModel(
            AuthRepository authRepository,
            BirthdayRepository birthdayRepository,
            WhatsAppConfigRepository whatsAppConfigRepository
    ) {
        this.authRepository = authRepository;
        this.birthdayRepository = birthdayRepository;
        this.whatsAppConfigRepository = whatsAppConfigRepository;
    }

    public LiveData<UiState> getUiState() {
        return uiState;
    }

    public LiveData<WhatsAppBotStatus> getWhatsappStatus() {
        return whatsappStatus;
    }

    public LiveData<WhatsAppExecutionLog> getLatestExecutionLog() {
        return latestExecutionLog;
    }

    public LiveData<ToastEvent> getToastEvent() {
        return toastEvent;
    }

    public LiveData<Boolean> getClearFormEvent() {
        return clearFormEvent;
    }

    public void consumeToastEvent() {
        toastEvent.setValue(null);
    }

    public void consumeClearFormEvent() {
        clearFormEvent.setValue(false);
    }

    public void initialize() {
        if (initialized) {
            return;
        }
        initialized = true;
        authRepository.resolveCurrentUserRole(new ResultCallback<UserRole>() {
            @Override
            public void onSuccess(UserRole role) {
                currentUserRole = role != null ? role : UserRole.VOLUNTEER;
                loadBirthdays();
            }

            @Override
            public void onError(Exception error) {
                currentUserRole = UserRole.VOLUNTEER;
                loadBirthdays();
            }
        });
    }

    public void startObservingWhatsapp() {
        if (whatsappStatusListener == null) {
            whatsappStatusListener = whatsAppConfigRepository.observeStatus(new ResultCallback<WhatsAppBotStatus>() {
                @Override
                public void onSuccess(WhatsAppBotStatus status) {
                    whatsappStatus.setValue(status != null ? status : WhatsAppBotStatus.offline());
                }

                @Override
                public void onError(Exception error) {
                }
            });
        }
        whatsAppConfigRepository.getLatestExecutionLog(new ResultCallback<WhatsAppExecutionLog>() {
            @Override
            public void onSuccess(WhatsAppExecutionLog log) {
                latestExecutionLog.setValue(log);
            }

            @Override
            public void onError(Exception error) {
            }
        });
    }

    public void stopObservingWhatsapp() {
        if (whatsappStatusListener != null) {
            whatsappStatusListener.remove();
            whatsappStatusListener = null;
        }
    }

    @Override
    protected void onCleared() {
        stopObservingWhatsapp();
        super.onCleared();
    }

    public void loadBirthdays() {
        UiState current = uiState.getValue();
        boolean saving = current != null && current.isSavingNew();
        uiState.setValue(new UiState(true, saving, Collections.emptyList(), currentUserRole, null, null));

        birthdayRepository.getAllBirthdays(new ResultCallback<List<Birthday>>() {
            @Override
            public void onSuccess(List<Birthday> birthdays) {
                UiState latest = uiState.getValue();
                boolean stillSaving = latest != null && latest.isSavingNew();
                uiState.setValue(new UiState(false, stillSaving, birthdays, currentUserRole, null, null));
            }

            @Override
            public void onError(Exception error) {
                String msg = FirestoreErrorMapper.toUserMessage(
                        error,
                        "Não foi possível carregar os aniversários."
                );
                uiState.setValue(new UiState(
                        false,
                        false,
                        Collections.emptyList(),
                        currentUserRole,
                        "Não foi possível carregar os aniversários.",
                        null
                ));
                toastEvent.setValue(new ToastEvent(msg, true));
            }
        });
    }

    public void addBirthday(String rawName, String rawPhone, String rawDate, String creatorUid) {
        BirthdayValidator.ParsedBirthdayInput parsed;
        try {
            parsed = BirthdayValidator.validate(rawName, rawPhone, rawDate);
        } catch (IllegalArgumentException validationError) {
            toastEvent.setValue(new ToastEvent(validationError.getMessage(), true));
            return;
        }

        setSavingState(true, null);

        birthdayRepository.addBirthday(parsed, creatorUid, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                setSavingState(false, null);
                clearFormEvent.setValue(true);
                toastEvent.setValue(new ToastEvent("Aniversário guardado! O bot enviará parabéns no dia.", false));
                loadBirthdays();
            }

            @Override
            public void onError(Exception error) {
                setSavingState(false, null);
                toastEvent.setValue(new ToastEvent(
                        FirestoreErrorMapper.toUserMessage(error, "Não foi possível guardar o aniversário."),
                        true
                ));
            }
        });
    }

    public void toggleStatus(Birthday birthday) {
        BirthdayStatus nextStatus = birthday.getStatus().toggle();
        setSavingState(false, birthday.getId());

        birthdayRepository.updateActiveStatus(birthday, nextStatus.isActive(), new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                toastEvent.setValue(new ToastEvent(nextStatus.getFeedbackMessage(), false));
                loadBirthdays();
            }

            @Override
            public void onError(Exception error) {
                setSavingState(false, null);
                toastEvent.setValue(new ToastEvent(
                        FirestoreErrorMapper.toUserMessage(
                                error,
                                "Não foi possível atualizar o estado do aniversário."
                        ),
                        true
                ));
            }
        });
    }

    public void deleteBirthday(Birthday birthday) {
        setSavingState(false, birthday.getId());
        birthdayRepository.deleteBirthday(birthday.getId(), new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                toastEvent.setValue(new ToastEvent("Aniversário removido.", false));
                loadBirthdays();
            }

            @Override
            public void onError(Exception error) {
                setSavingState(false, null);
                toastEvent.setValue(new ToastEvent(
                        FirestoreErrorMapper.toUserMessage(
                                error,
                                "Não foi possível remover o aniversário."
                        ),
                        true
                ));
            }
        });
    }

    private void setSavingState(boolean savingNew, @Nullable String busyBirthdayId) {
        UiState current = uiState.getValue();
        if (current == null) {
            return;
        }
        uiState.setValue(new UiState(
                current.isLoading(),
                savingNew,
                current.getBirthdays(),
                current.getUserRole(),
                current.getErrorMessage(),
                busyBirthdayId
        ));
    }
}

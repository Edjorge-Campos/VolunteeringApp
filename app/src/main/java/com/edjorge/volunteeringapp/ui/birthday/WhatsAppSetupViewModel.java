package com.edjorge.volunteeringapp.ui.birthday;

import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import com.edjorge.volunteeringapp.model.WhatsAppBotStatus;
import com.edjorge.volunteeringapp.model.WhatsAppExecutionLog;
import com.edjorge.volunteeringapp.model.WhatsAppGroup;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.WhatsAppConfigRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirebaseWhatsAppConfigRepository;
import com.edjorge.volunteeringapp.repository.firebase.FirestoreErrorMapper;

public class WhatsAppSetupViewModel extends ViewModel {

    public static final class FeedbackBanner {
        private final String message;
        private final boolean error;

        public FeedbackBanner(String message, boolean error) {
            this.message = message;
            this.error = error;
        }

        public String getMessage() {
            return message;
        }

        public boolean isError() {
            return error;
        }
    }

    private final WhatsAppConfigRepository configRepository;

    private final MutableLiveData<WhatsAppBotStatus> botStatus =
            new MutableLiveData<>(WhatsAppBotStatus.offline());
    private final MutableLiveData<WhatsAppExecutionLog> latestLog = new MutableLiveData<>();
    private final MutableLiveData<FeedbackBanner> feedback = new MutableLiveData<>();
    private final MutableLiveData<String> pendingCommandId = new MutableLiveData<>("");
    private final MutableLiveData<String> toastMessage = new MutableLiveData<>();

    private WhatsAppConfigRepository.ListenerHandle statusListener;
    private boolean autoQrRequested = false;

    public WhatsAppSetupViewModel() {
        this(new FirebaseWhatsAppConfigRepository());
    }

    public WhatsAppSetupViewModel(WhatsAppConfigRepository configRepository) {
        this.configRepository = configRepository;
    }

    public LiveData<WhatsAppBotStatus> getBotStatus() {
        return botStatus;
    }

    public LiveData<WhatsAppExecutionLog> getLatestLog() {
        return latestLog;
    }

    public LiveData<FeedbackBanner> getFeedback() {
        return feedback;
    }

    public LiveData<String> getPendingCommandId() {
        return pendingCommandId;
    }

    public LiveData<String> getToastMessage() {
        return toastMessage;
    }

    public void consumeToastMessage() {
        toastMessage.setValue(null);
    }

    public boolean isBusy() {
        String pending = pendingCommandId.getValue();
        return pending != null && !pending.isEmpty();
    }

    public void startObserving() {
        if (statusListener == null) {
            statusListener = configRepository.observeStatus(new ResultCallback<WhatsAppBotStatus>() {
                @Override
                public void onSuccess(WhatsAppBotStatus status) {
                    WhatsAppBotStatus resolved = status != null ? status : WhatsAppBotStatus.offline();
                    if (resolved.getEffectiveState(System.currentTimeMillis()).isConnected()) {
                        autoQrRequested = false;
                    }
                    reconcilePendingCommand(resolved);
                    botStatus.setValue(resolved);
                }

                @Override
                public void onError(Exception error) {
                    feedback.setValue(new FeedbackBanner(
                            FirestoreErrorMapper.toUserMessage(error, "Não foi possível ler o estado do WhatsApp."),
                            true
                    ));
                }
            });
        }
        loadLatestLog();
    }

    public void stopObserving() {
        if (statusListener != null) {
            statusListener.remove();
            statusListener = null;
        }
    }

    @Override
    protected void onCleared() {
        stopObserving();
        super.onCleared();
    }

    public void loadLatestLog() {
        configRepository.getLatestExecutionLog(new ResultCallback<WhatsAppExecutionLog>() {
            @Override
            public void onSuccess(@Nullable WhatsAppExecutionLog log) {
                latestLog.setValue(log);
            }

            @Override
            public void onError(Exception error) {
            }
        });
    }

    public void maybeAutoStartQr(String uid) {
        WhatsAppBotStatus current = currentStatus();
        long now = System.currentTimeMillis();
        if (autoQrRequested
                || !current.isServerReachable(now)
                || current.getEffectiveState(now).isConnected()
                || current.hasQrCode()
                || isBusy()) {
            return;
        }
        autoQrRequested = true;
        sendCommand(WhatsAppConfigRepository.ACTION_START_QR, "", "A preparar QR Code…", uid);
    }

    public void sendCommand(String action, String phoneNumber, String progressMessage, String uid) {
        feedback.setValue(new FeedbackBanner(progressMessage, false));
        pendingCommandId.setValue("sending");

        configRepository.sendCommand(action, phoneNumber, uid, new ResultCallback<String>() {
            @Override
            public void onSuccess(String requestId) {
                pendingCommandId.setValue(requestId != null ? requestId : "");
            }

            @Override
            public void onError(Exception error) {
                pendingCommandId.setValue("");
                feedback.setValue(new FeedbackBanner(
                        FirestoreErrorMapper.toUserMessage(error, "Não foi possível enviar o pedido."),
                        true
                ));
            }
        });
    }

    public void saveSelectedGroup(WhatsAppGroup group, String uid) {
        configRepository.saveSelectedGroup(group, uid, new ResultCallback<Void>() {
            @Override
            public void onSuccess(Void result) {
                feedback.setValue(new FeedbackBanner(
                        "Grupo '" + group.getDisplayName() + "' guardado com sucesso!",
                        false
                ));
                toastMessage.setValue("Grupo selecionado!");
            }

            @Override
            public void onError(Exception error) {
                feedback.setValue(new FeedbackBanner(
                        FirestoreErrorMapper.toUserMessage(error, "Não foi possível guardar o grupo."),
                        true
                ));
            }
        });
    }

    public WhatsAppBotStatus currentStatus() {
        WhatsAppBotStatus value = botStatus.getValue();
        return value != null ? value : WhatsAppBotStatus.offline();
    }

    private void reconcilePendingCommand(WhatsAppBotStatus status) {
        String pending = pendingCommandId.getValue();
        if (pending == null || pending.isEmpty() || "sending".equals(pending)) {
            return;
        }
        if (!pending.equals(status.getLastCommandId())) {
            return;
        }
        String cmdStatus = status.getLastCommandStatus();
        if ("OK".equalsIgnoreCase(cmdStatus)) {
            pendingCommandId.setValue("");
            String msg = status.getLastCommandMessage().isEmpty()
                    ? "Pedido concluído com sucesso!"
                    : status.getLastCommandMessage();
            feedback.setValue(new FeedbackBanner(msg, false));
            loadLatestLog();
        } else if ("ERROR".equalsIgnoreCase(cmdStatus)) {
            pendingCommandId.setValue("");
            String msg = status.getLastCommandMessage().isEmpty()
                    ? "Não foi possível concluir o pedido."
                    : status.getLastCommandMessage();
            feedback.setValue(new FeedbackBanner(msg, true));
        } else if ("RUNNING".equalsIgnoreCase(cmdStatus)) {
            String msg = status.getLastCommandMessage().isEmpty()
                    ? "A processar pedido…"
                    : status.getLastCommandMessage();
            feedback.setValue(new FeedbackBanner(msg, false));
        }
    }
}

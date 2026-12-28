package com.edjorge.volunteeringapp.domain;

import com.edjorge.volunteeringapp.model.AuthException;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.RegisterCredentials;
import com.edjorge.volunteeringapp.repository.ResultCallback;

public final class RegisterRequestCoordinator {
    private static final String DEFAULT_ERROR_MESSAGE =
            "Não foi possível criar a conta. Tenta novamente.";

    public interface StateListener {
        void onStateChanged(RegisterState state);
    }

    private final RegisterAccountUseCase registerAccountUseCase;
    private RegisterState state = RegisterState.idle();

    public RegisterRequestCoordinator(RegisterAccountUseCase registerAccountUseCase) {
        this.registerAccountUseCase = registerAccountUseCase;
    }

    public RegisterState getState() {
        return state;
    }

    public boolean submit(RegisterCredentials credentials, StateListener listener) {
        if (state.getStatus() == RegisterState.Status.LOADING) {
            return false;
        }

        RegisterValidationResult validation = registerAccountUseCase.validate(credentials);
        if (!validation.isValid()) {
            updateState(RegisterState.error(validation.getFirstError()), listener);
            return false;
        }

        updateState(RegisterState.loading(), listener);
        registerAccountUseCase.execute(credentials, new ResultCallback<AuthenticatedUser>() {
            @Override
            public void onSuccess(AuthenticatedUser result) {
                updateState(RegisterState.success("Registado com sucesso"), listener);
            }

            @Override
            public void onError(Exception error) {
                String message = (error instanceof AuthException && error.getMessage() != null)
                        ? error.getMessage()
                        : DEFAULT_ERROR_MESSAGE;
                updateState(RegisterState.error(message), listener);
            }
        });
        return true;
    }

    private void updateState(RegisterState newState, StateListener listener) {
        state = newState;
        listener.onStateChanged(newState);
    }
}

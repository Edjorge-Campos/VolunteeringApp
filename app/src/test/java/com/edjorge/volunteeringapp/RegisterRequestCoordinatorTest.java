package com.edjorge.volunteeringapp;

import com.edjorge.volunteeringapp.domain.RegisterAccountUseCase;
import com.edjorge.volunteeringapp.domain.RegisterRequestCoordinator;
import com.edjorge.volunteeringapp.domain.RegisterState;
import com.edjorge.volunteeringapp.model.AuthException;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.RegisterCredentials;
import com.edjorge.volunteeringapp.model.enums.UserRole;
import com.edjorge.volunteeringapp.repository.AuthRepository;
import com.edjorge.volunteeringapp.repository.ResultCallback;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class RegisterRequestCoordinatorTest {

    private static final RegisterCredentials VALID_CREDENTIALS =
            new RegisterCredentials("Ana", "ana@example.com", "Password1", "Password1");

    @Test
    public void representaEstadoDeCarregamentoEnquantoPedidoEstaPendente() {
        FakeAuthRepository repository = new FakeAuthRepository();
        RegisterRequestCoordinator coordinator = newCoordinator(repository);

        assertTrue(coordinator.submit(VALID_CREDENTIALS, state -> {
        }));
        assertEquals(RegisterState.Status.LOADING, coordinator.getState().getStatus());
        assertEquals(1, repository.createUserCalls);
    }

    @Test
    public void representaSucessoQuandoRegistoTermina() {
        FakeAuthRepository repository = new FakeAuthRepository();
        RegisterRequestCoordinator coordinator = newCoordinator(repository);

        coordinator.submit(VALID_CREDENTIALS, state -> {
        });
        repository.completeSuccessfully();

        assertEquals(RegisterState.Status.SUCCESS, coordinator.getState().getStatus());
    }

    @Test
    public void representaErroGenericoQuandoRegistoFalhaComExcecaoInesperada() {
        FakeAuthRepository repository = new FakeAuthRepository();
        RegisterRequestCoordinator coordinator = newCoordinator(repository);

        coordinator.submit(VALID_CREDENTIALS, state -> {
        });
        repository.completeWithError(new IllegalStateException("network failure"));

        assertEquals(RegisterState.Status.ERROR, coordinator.getState().getStatus());
        assertEquals(
                "Não foi possível criar a conta. Tenta novamente.",
                coordinator.getState().getMessage()
        );
    }

    @Test
    public void representaErroMapeadoQuandoRepositorioDevolveAuthException() {
        FakeAuthRepository repository = new FakeAuthRepository();
        RegisterRequestCoordinator coordinator = newCoordinator(repository);

        coordinator.submit(VALID_CREDENTIALS, state -> {
        });
        repository.completeWithError(new AuthException("O registo público está desativado."));

        assertEquals(RegisterState.Status.ERROR, coordinator.getState().getStatus());
        assertEquals("O registo público está desativado.", coordinator.getState().getMessage());
    }

    @Test
    public void impedePedidosDuplicadosDuranteCarregamento() {
        FakeAuthRepository repository = new FakeAuthRepository();
        RegisterRequestCoordinator coordinator = newCoordinator(repository);

        assertTrue(coordinator.submit(VALID_CREDENTIALS, state -> {
        }));
        assertFalse(coordinator.submit(VALID_CREDENTIALS, state -> {
        }));

        assertEquals(1, repository.createUserCalls);
    }

    private RegisterRequestCoordinator newCoordinator(FakeAuthRepository repository) {
        return new RegisterRequestCoordinator(new RegisterAccountUseCase(repository));
    }

    private static final class FakeAuthRepository implements AuthRepository {
        private ResultCallback<AuthenticatedUser> pendingCallback;
        private int createUserCalls;

        @Override
        public AuthenticatedUser getCurrentUser() {
            return null;
        }

        @Override
        public void verifyAuthenticatedSession(ResultCallback<AuthenticatedUser> callback) {
            callback.onError(new AuthException("Sem sessão ativa."));
        }

        @Override
        public void verifyAdminSession(ResultCallback<AuthenticatedUser> callback) {
            callback.onError(new AuthException("Sem sessão ativa."));
        }

        @Override
        public void verifyTesterSession(ResultCallback<AuthenticatedUser> callback) {
            callback.onError(new AuthException("Sem sessão ativa."));
        }

        @Override
        public void resolveCurrentUserRole(ResultCallback<UserRole> callback) {
            callback.onSuccess(UserRole.ADMIN);
        }

        @Override
        public void createUser(String email, String password, ResultCallback<AuthenticatedUser> callback) {
            createUserCalls++;
            pendingCallback = callback;
        }

        @Override
        public void signIn(String email, String password, ResultCallback<AuthenticatedUser> callback) {
            pendingCallback = callback;
        }

        @Override
        public void sendPasswordResetEmail(String email, ResultCallback<Void> callback) {
            callback.onSuccess(null);
        }

        @Override
        public void signOut() {
        }

        private void completeSuccessfully() {
            pendingCallback.onSuccess(new AuthenticatedUser("uid-1", "ana@example.com", "Ana", UserRole.ADMIN));
        }

        private void completeWithError(Exception exception) {
            pendingCallback.onError(exception);
        }
    }
}

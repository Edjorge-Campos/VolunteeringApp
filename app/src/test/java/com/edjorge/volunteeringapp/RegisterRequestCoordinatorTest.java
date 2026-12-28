package com.edjorge.volunteeringapp;

import com.edjorge.volunteeringapp.domain.RegisterAccountUseCase;
import com.edjorge.volunteeringapp.domain.RegisterRequestCoordinator;
import com.edjorge.volunteeringapp.domain.RegisterState;
import com.edjorge.volunteeringapp.model.AuthException;
import com.edjorge.volunteeringapp.model.AuthenticatedUser;
import com.edjorge.volunteeringapp.model.RegisterCredentials;
import com.edjorge.volunteeringapp.model.UserProfile;
import com.edjorge.volunteeringapp.model.WeeklyAvailability;
import com.edjorge.volunteeringapp.model.enums.UserRole;
import com.edjorge.volunteeringapp.repository.AuthRepository;
import com.edjorge.volunteeringapp.repository.ResultCallback;
import com.edjorge.volunteeringapp.repository.UserRepository;

import org.junit.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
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

    @Test
    public void criaContaComoVoluntarioEGuardaPerfilInicial() {
        FakeAuthRepository authRepository = new FakeAuthRepository();
        FakeUserRepository userRepository = new FakeUserRepository();
        RegisterAccountUseCase useCase = new RegisterAccountUseCase(authRepository, userRepository);
        AtomicReference<AuthenticatedUser> createdUser = new AtomicReference<>();
        AtomicReference<Exception> failure = new AtomicReference<>();

        useCase.execute(VALID_CREDENTIALS, new ResultCallback<AuthenticatedUser>() {
            @Override
            public void onSuccess(AuthenticatedUser result) {
                createdUser.set(result);
            }

            @Override
            public void onError(Exception error) {
                failure.set(error);
            }
        });
        authRepository.completeSuccessfully();

        assertNull(failure.get());
        assertEquals("Ana", authRepository.lastDisplayName);
        assertEquals("ana@example.com", authRepository.lastEmail);
        assertEquals("Password1", authRepository.lastPassword);
        assertEquals(UserRole.VOLUNTEER, createdUser.get().getRole());
        assertEquals(1, userRepository.createInitialProfileCalls);
        assertEquals("uid-1", userRepository.lastUserId);
        assertEquals("ana@example.com", userRepository.lastEmail);
        assertEquals("Ana", userRepository.lastDisplayName);
    }

    @Test
    public void concluiRegistoMesmoSePerfilInicialFalhar() {
        FakeAuthRepository authRepository = new FakeAuthRepository();
        FakeUserRepository userRepository = new FakeUserRepository();
        userRepository.failCreateInitialProfile = new RuntimeException("offline");
        RegisterAccountUseCase useCase = new RegisterAccountUseCase(authRepository, userRepository);
        AtomicReference<AuthenticatedUser> createdUser = new AtomicReference<>();
        AtomicReference<Exception> failure = new AtomicReference<>();

        useCase.execute(VALID_CREDENTIALS, new ResultCallback<AuthenticatedUser>() {
            @Override
            public void onSuccess(AuthenticatedUser result) {
                createdUser.set(result);
            }

            @Override
            public void onError(Exception error) {
                failure.set(error);
            }
        });
        authRepository.completeSuccessfully();

        assertNull(failure.get());
        assertEquals(1, userRepository.createInitialProfileCalls);
        assertEquals(UserRole.VOLUNTEER, createdUser.get().getRole());
    }

    @Test
    public void naoChamaRepositoriosQuandoCredenciaisSaoInvalidas() {
        FakeAuthRepository authRepository = new FakeAuthRepository();
        FakeUserRepository userRepository = new FakeUserRepository();
        RegisterAccountUseCase useCase = new RegisterAccountUseCase(authRepository, userRepository);
        AtomicReference<Exception> failure = new AtomicReference<>();

        useCase.execute(
                new RegisterCredentials("", "ana@example.com", "Password1", "Password1"),
                new ResultCallback<AuthenticatedUser>() {
                    @Override
                    public void onSuccess(AuthenticatedUser result) {
                    }

                    @Override
                    public void onError(Exception error) {
                        failure.set(error);
                    }
                }
        );

        assertTrue(failure.get() instanceof IllegalArgumentException);
        assertEquals(0, authRepository.createUserCalls);
        assertEquals(0, userRepository.createInitialProfileCalls);
    }

    private RegisterRequestCoordinator newCoordinator(FakeAuthRepository repository) {
        return new RegisterRequestCoordinator(new RegisterAccountUseCase(repository));
    }

    private static final class FakeAuthRepository implements AuthRepository {
        private ResultCallback<AuthenticatedUser> pendingCallback;
        private int createUserCalls;
        private String lastDisplayName;
        private String lastEmail;
        private String lastPassword;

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
            lastEmail = email;
            lastPassword = password;
            pendingCallback = callback;
        }

        @Override
        public void createUser(
                String displayName,
                String email,
                String password,
                ResultCallback<AuthenticatedUser> callback
        ) {
            lastDisplayName = displayName;
            createUser(email, password, callback);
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
            pendingCallback.onSuccess(new AuthenticatedUser("uid-1", "ana@example.com", "Ana", UserRole.VOLUNTEER));
        }

        private void completeWithError(Exception exception) {
            pendingCallback.onError(exception);
        }
    }

    private static final class FakeUserRepository implements UserRepository {
        private int createInitialProfileCalls;
        private String lastUserId;
        private String lastEmail;
        private String lastDisplayName;
        private Exception failCreateInitialProfile;

        @Override
        public void getProfile(String userId, String fallbackEmail, ResultCallback<UserProfile> callback) {
            callback.onSuccess(null);
        }

        @Override
        public void createInitialProfile(String userId, String email, String displayName, ResultCallback<Void> callback) {
            createInitialProfileCalls++;
            lastUserId = userId;
            lastEmail = email;
            lastDisplayName = displayName;
            if (failCreateInitialProfile != null) {
                callback.onError(failCreateInitialProfile);
            } else {
                callback.onSuccess(null);
            }
        }

        @Override
        public void saveProfile(UserProfile profile, ResultCallback<Void> callback) {
            callback.onSuccess(null);
        }

        @Override
        public void updatePhoneNumber(String userId, String phoneNumber, ResultCallback<Void> callback) {
            callback.onSuccess(null);
        }

        @Override
        public void updateAvailability(String userId, WeeklyAvailability availability, ResultCallback<Void> callback) {
            callback.onSuccess(null);
        }
    }
}

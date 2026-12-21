package gt.edu.cunoc.academic.identity.features.login.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import gt.edu.cunoc.academic.identity.application.exception.InvalidCredentialsException;
import gt.edu.cunoc.academic.identity.application.port.out.IPasswordHasher;
import gt.edu.cunoc.academic.identity.application.port.out.ITokenIssuer;
import gt.edu.cunoc.academic.identity.application.port.out.IUserRepository;
import gt.edu.cunoc.academic.identity.application.port.out.IssuedToken;
import gt.edu.cunoc.academic.identity.domain.AppUser;
import gt.edu.cunoc.academic.identity.domain.Role;

class LoginUseCaseTest {

    private static final AppUser ASSISTANT = new AppUser(7L, "asistente", "$2a$10$hash", Role.ASSISTANT);

    private IUserRepository users;
    private IPasswordHasher passwords;
    private ITokenIssuer tokens;
    private LoginUseCase useCase;

    @BeforeEach
    void setUp() {
        users = mock(IUserRepository.class);
        passwords = mock(IPasswordHasher.class);
        tokens = mock(ITokenIssuer.class);
        useCase = new LoginUseCase(users, passwords, tokens);
    }

    @Test
    void issuesATokenForValidCredentials() {
        when(users.findByUsername("asistente")).thenReturn(Optional.of(ASSISTANT));
        when(passwords.matches("Clave.2026", "$2a$10$hash")).thenReturn(true);
        when(tokens.issue(ASSISTANT)).thenReturn(new IssuedToken("jwt-firmado", Duration.ofMinutes(30)));

        LoginResult result = useCase.handle(new LoginCommand(" asistente ", "Clave.2026"));

        assertThat(result.accessToken()).isEqualTo("jwt-firmado");
        assertThat(result.expiresInSeconds()).isEqualTo(1800);
    }

    @Test
    void rejectsAWrongPasswordWithoutIssuingAToken() {
        when(users.findByUsername("asistente")).thenReturn(Optional.of(ASSISTANT));
        when(passwords.matches("otra", "$2a$10$hash")).thenReturn(false);

        assertThatThrownBy(() -> useCase.handle(new LoginCommand("asistente", "otra")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Usuario o contraseña incorrectos");
        verify(tokens, never()).issue(any());
    }

    @Test
    void anUnknownUserStillPaysTheComparisonAndGetsTheSameError() {
        when(users.findByUsername("nadie")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.handle(new LoginCommand("nadie", "Clave.2026")))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage("Usuario o contraseña incorrectos");
        verify(passwords).matches(any(), isNull());
        verify(tokens, never()).issue(any());
    }

    @Test
    void neverPrintsThePassword() {
        assertThat(new LoginCommand("asistente", "Secreta.2026").toString()).doesNotContain("Secreta");
    }
}

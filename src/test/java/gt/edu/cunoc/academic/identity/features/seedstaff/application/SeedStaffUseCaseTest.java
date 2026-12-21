package gt.edu.cunoc.academic.identity.features.seedstaff.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import gt.edu.cunoc.academic.identity.application.port.out.IPasswordHasher;
import gt.edu.cunoc.academic.identity.application.port.out.IUserRepository;
import gt.edu.cunoc.academic.identity.domain.AppUser;
import gt.edu.cunoc.academic.identity.domain.Role;
import gt.edu.cunoc.academic.identity.features.seedstaff.application.SeedStaffCommand.StaffAccount;

class SeedStaffUseCaseTest {

    private IUserRepository users;
    private IPasswordHasher passwords;
    private SeedStaffUseCase useCase;

    @BeforeEach
    void setUp() {
        users = mock(IUserRepository.class);
        passwords = mock(IPasswordHasher.class);
        useCase = new SeedStaffUseCase(users, passwords);
        when(passwords.hash(any())).thenAnswer(call -> "hash-de-" + call.getArgument(0, String.class).length());
        when(users.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    @Test
    void createsTheMissingAccountWithTheHashAndKeepsTheExistingOne() {
        when(users.existsByUsername("coordinador")).thenReturn(true);
        when(users.existsByUsername("asistente")).thenReturn(false);

        SeedStaffResult result = useCase.handle(new SeedStaffCommand(List.of(
                new StaffAccount(Role.COORDINATOR, "coordinador", "Clave.Coordinador"),
                new StaffAccount(Role.ASSISTANT, " asistente ", "Clave.Asistente"))));

        assertThat(result.created()).containsExactly(Role.ASSISTANT);
        ArgumentCaptor<AppUser> saved = ArgumentCaptor.forClass(AppUser.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().username()).isEqualTo("asistente");
        assertThat(saved.getValue().role()).isEqualTo(Role.ASSISTANT);
        assertThat(saved.getValue().passwordHash()).isEqualTo("hash-de-15").doesNotContain("Clave");
    }

    @Test
    void createsNothingWhenEveryAccountExists() {
        when(users.existsByUsername(any())).thenReturn(true);

        SeedStaffResult result = useCase.handle(new SeedStaffCommand(List.of(
                new StaffAccount(Role.COORDINATOR, "coordinador", "Clave.Coordinador"))));

        assertThat(result.created()).isEmpty();
        verify(users, never()).save(any());
    }
}

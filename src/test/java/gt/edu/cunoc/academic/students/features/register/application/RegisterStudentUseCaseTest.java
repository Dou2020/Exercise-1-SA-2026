package gt.edu.cunoc.academic.students.features.register.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import gt.edu.cunoc.academic.students.application.exception.DuplicateCarneException;
import gt.edu.cunoc.academic.students.application.port.out.IStudentRepository;
import gt.edu.cunoc.academic.students.domain.Student;

class RegisterStudentUseCaseTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-11T15:00:00Z"),
            ZoneId.of("America/Guatemala"));

    private IStudentRepository students;
    private RegisterStudentUseCase useCase;

    @BeforeEach
    void setUp() {
        students = mock(IStudentRepository.class);
        useCase = new RegisterStudentUseCase(students, CLOCK);
    }

    @Test
    void registersTheStudentWithNormalizedData() {
        when(students.existsByCarne("202612345")).thenReturn(false);
        when(students.save(any())).thenAnswer(call -> {
            Student s = call.getArgument(0);
            return new Student(1L, s.carne(), s.name(), s.email(), s.registeredAt());
        });

        RegisterStudentResult result = useCase.handle(
                new RegisterStudentCommand("202612345", "  Ana López ", " Ana.Lopez@Ejemplo.com "));

        assertThat(result.id()).isEqualTo(1L);
        assertThat(result.name()).isEqualTo("Ana López");
        assertThat(result.email()).isEqualTo("ana.lopez@ejemplo.com");
        assertThat(result.registeredAt().getOffset().getTotalSeconds()).isEqualTo(-6 * 3600);
    }

    @Test
    void rejectsADuplicateCarne() {
        when(students.existsByCarne("202612345")).thenReturn(true);

        assertThatThrownBy(() -> useCase.handle(
                new RegisterStudentCommand("202612345", "Ana López", "ana@ejemplo.com")))
                .isInstanceOf(DuplicateCarneException.class)
                .hasMessage("Ya existe un estudiante con ese carné");
        verify(students, never()).save(any());
    }
}

package gt.edu.cunoc.academic.courses.features.register.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import gt.edu.cunoc.academic.courses.application.exception.DuplicateCourseCodeException;
import gt.edu.cunoc.academic.courses.application.port.out.ICourseRepository;
import gt.edu.cunoc.academic.courses.domain.Course;

class RegisterCourseUseCaseTest {

    private ICourseRepository courses;
    private RegisterCourseUseCase useCase;

    @BeforeEach
    void setUp() {
        courses = mock(ICourseRepository.class);
        useCase = new RegisterCourseUseCase(courses);
    }

    @Test
    void registersTheCourseWithAnUppercaseCodeAndAllSeatsFree() {
        when(courses.existsByCode("IS-101")).thenReturn(false);
        when(courses.save(any())).thenAnswer(call -> {
            Course c = call.getArgument(0);
            return new Course(1L, c.code(), c.name(), c.capacity(), c.availableSeats());
        });

        RegisterCourseResult result = useCase.handle(
                new RegisterCourseCommand(" is-101 ", "Introducción a la programación", 30));

        assertThat(result.code()).isEqualTo("IS-101");
        assertThat(result.capacity()).isEqualTo(30);
        assertThat(result.availableSeats()).isEqualTo(30);
    }

    @Test
    void rejectsADuplicateCodeComparedInUppercase() {
        when(courses.existsByCode("IS-101")).thenReturn(true);

        assertThatThrownBy(() -> useCase.handle(new RegisterCourseCommand("is-101", "Otro curso", 10)))
                .isInstanceOf(DuplicateCourseCodeException.class)
                .hasMessage("Ya existe un curso con ese código");
        verify(courses, never()).save(any());
    }
}

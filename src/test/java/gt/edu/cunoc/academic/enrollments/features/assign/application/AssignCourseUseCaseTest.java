package gt.edu.cunoc.academic.enrollments.features.assign.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import gt.edu.cunoc.academic.courses.application.ICourseCatalog;
import gt.edu.cunoc.academic.courses.application.readmodel.CourseSummary;
import gt.edu.cunoc.academic.enrollments.application.exception.CourseAlreadyAssignedException;
import gt.edu.cunoc.academic.enrollments.application.exception.CourseFullException;
import gt.edu.cunoc.academic.enrollments.application.exception.CourseNotFoundException;
import gt.edu.cunoc.academic.enrollments.application.exception.StudentNotFoundException;
import gt.edu.cunoc.academic.enrollments.application.port.out.IEnrollmentRepository;
import gt.edu.cunoc.academic.enrollments.domain.Enrollment;
import gt.edu.cunoc.academic.students.application.IStudentLookup;

/** Pruebas unitarias sin Spring: los puertos son dobles de Mockito. */
class AssignCourseUseCaseTest {

    private static final long STUDENT = 7L;
    private static final long COURSE = 3L;
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-11T15:00:00Z"),
            ZoneId.of("America/Guatemala"));

    private IStudentLookup students;
    private ICourseCatalog courses;
    private IEnrollmentRepository enrollments;
    private AssignCourseUseCase useCase;

    @BeforeEach
    void setUp() {
        students = mock(IStudentLookup.class);
        courses = mock(ICourseCatalog.class);
        enrollments = mock(IEnrollmentRepository.class);
        useCase = new AssignCourseUseCase(students, courses, enrollments, CLOCK);
    }

    @Test
    void assignsTheCourseAndReservesASeat() {
        givenStudentAndCourseExist();
        when(courses.reserveSeat(COURSE)).thenReturn(true);
        when(enrollments.save(any())).thenAnswer(call -> {
            Enrollment e = call.getArgument(0);
            return new Enrollment(1L, e.studentId(), e.courseId(), e.assignedAt());
        });

        AssignCourseResult result = useCase.handle(new AssignCourseCommand(STUDENT, COURSE));

        assertThat(result.studentId()).isEqualTo(STUDENT);
        assertThat(result.courseId()).isEqualTo(COURSE);
        assertThat(result.courseCode()).isEqualTo("IS-101");
        assertThat(result.courseName()).isEqualTo("Introducción a la programación");
        assertThat(result.assignedAt()).isEqualTo(OffsetDateTime.parse("2026-12-11T09:00:00-06:00"));
        verify(courses).reserveSeat(COURSE);
    }

    @Test
    void rejectsAMissingStudentBeforeLookingAtTheCourse() {
        when(students.existsById(STUDENT)).thenReturn(false);

        assertThatThrownBy(() -> useCase.handle(new AssignCourseCommand(STUDENT, COURSE)))
                .isInstanceOf(StudentNotFoundException.class)
                .hasMessage("Estudiante no encontrado");
        verify(courses, never()).findSummaryById(anyLong());
        verify(courses, never()).reserveSeat(anyLong());
    }

    @Test
    void rejectsAMissingCourse() {
        when(students.existsById(STUDENT)).thenReturn(true);
        when(courses.findSummaryById(COURSE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.handle(new AssignCourseCommand(STUDENT, COURSE)))
                .isInstanceOf(CourseNotFoundException.class)
                .hasMessage("Curso no encontrado");
        verify(courses, never()).reserveSeat(anyLong());
    }

    @Test
    void rejectsACourseAlreadyAssignedWithoutTakingASeat() {
        givenStudentAndCourseExist();
        when(enrollments.existsByStudentIdAndCourseId(STUDENT, COURSE)).thenReturn(true);

        assertThatThrownBy(() -> useCase.handle(new AssignCourseCommand(STUDENT, COURSE)))
                .isInstanceOf(CourseAlreadyAssignedException.class)
                .hasMessage("El curso ya está asignado al estudiante");
        verify(courses, never()).reserveSeat(anyLong());
        verify(enrollments, never()).save(any());
    }

    @Test
    void rejectsAFullCourse() {
        givenStudentAndCourseExist();
        when(courses.reserveSeat(COURSE)).thenReturn(false);

        assertThatThrownBy(() -> useCase.handle(new AssignCourseCommand(STUDENT, COURSE)))
                .isInstanceOf(CourseFullException.class)
                .hasMessage("El curso no tiene cupo disponible");
        verify(enrollments, never()).save(any());
    }

    private void givenStudentAndCourseExist() {
        when(students.existsById(STUDENT)).thenReturn(true);
        when(courses.findSummaryById(COURSE))
                .thenReturn(Optional.of(new CourseSummary(COURSE, "IS-101", "Introducción a la programación")));
        when(enrollments.existsByStudentIdAndCourseId(STUDENT, COURSE)).thenReturn(false);
    }
}

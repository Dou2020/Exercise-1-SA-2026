package gt.edu.cunoc.academic.enrollments.features.listcoursestudents.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import gt.edu.cunoc.academic.configuration.AcademicConfiguration;
import gt.edu.cunoc.academic.courses.application.ICourseCatalog;
import gt.edu.cunoc.academic.courses.application.readmodel.CourseSummary;
import gt.edu.cunoc.academic.enrollments.application.exception.CourseNotFoundException;
import gt.edu.cunoc.academic.enrollments.application.exception.InvalidDateRangeException;
import gt.edu.cunoc.academic.enrollments.application.port.out.IEnrollmentRepository;
import gt.edu.cunoc.academic.enrollments.domain.Enrollment;
import gt.edu.cunoc.academic.students.application.IStudentLookup;
import gt.edu.cunoc.academic.students.application.readmodel.StudentSummary;

class ListCourseStudentsUseCaseTest {

    private static final long COURSE = 7L;
    private static final LocalDate DEC_1 = LocalDate.of(2026, 12, 1);
    private static final LocalDate DEC_10 = LocalDate.of(2026, 12, 10);
    private static final OffsetDateTime EARLY = OffsetDateTime.parse("2026-12-01T00:00:00-06:00");
    private static final OffsetDateTime LATE = OffsetDateTime.parse("2026-12-10T23:59:59-06:00");

    private ICourseCatalog courses;
    private IEnrollmentRepository enrollments;
    private IStudentLookup students;
    private ListCourseStudentsUseCase useCase;

    @BeforeEach
    void setUp() {
        courses = mock(ICourseCatalog.class);
        enrollments = mock(IEnrollmentRepository.class);
        students = mock(IStudentLookup.class);
        Clock clock = Clock.fixed(Instant.parse("2026-12-15T15:00:00Z"), AcademicConfiguration.ZONE);
        useCase = new ListCourseStudentsUseCase(courses, enrollments, students, clock);
        when(courses.findSummaryByCode("is-101")).thenReturn(Optional.of(new CourseSummary(COURSE, "IS-101", "Curso")));
    }

    @Test
    void searchesFromTheStartOfFromToTheStartOfTheDayAfterToInGuatemalaTime() {
        useCase.handle(new ListCourseStudentsQuery("is-101", DEC_1, DEC_10));

        verify(enrollments).findByCourseIdAssignedBetween(COURSE,
                OffsetDateTime.parse("2026-12-01T00:00:00-06:00"),
                OffsetDateTime.parse("2026-12-11T00:00:00-06:00"));
    }

    @Test
    void aSingleDayRangeCoversThatWholeDay() {
        useCase.handle(new ListCourseStudentsQuery("is-101", DEC_10, DEC_10));

        verify(enrollments).findByCourseIdAssignedBetween(COURSE,
                OffsetDateTime.parse("2026-12-10T00:00:00-06:00"),
                OffsetDateTime.parse("2026-12-11T00:00:00-06:00"));
    }

    @Test
    void returnsTheStudentsInAssignmentOrderWithTheirAssignmentDate() {
        when(enrollments.findByCourseIdAssignedBetween(any(Long.class), any(), any())).thenReturn(List.of(
                new Enrollment(20L, 2L, COURSE, EARLY),
                new Enrollment(21L, 1L, COURSE, LATE)));
        when(students.findSummariesByIds(List.of(2L, 1L))).thenReturn(List.of(
                new StudentSummary(1L, "202600001", "Ana", "ana@ejemplo.com"),
                new StudentSummary(2L, "202600002", "Luis", "luis@ejemplo.com")));

        List<CourseStudentResult> result = useCase.handle(new ListCourseStudentsQuery("is-101", DEC_1, DEC_10));

        assertThat(result).containsExactly(
                new CourseStudentResult(2L, "202600002", "Luis", "luis@ejemplo.com", EARLY),
                new CourseStudentResult(1L, "202600001", "Ana", "ana@ejemplo.com", LATE));
    }

    @Test
    void returnsAnEmptyListWithoutLookingUpStudentsWhenNobodyWasAssigned() {
        when(enrollments.findByCourseIdAssignedBetween(any(Long.class), any(), any())).thenReturn(List.of());

        assertThat(useCase.handle(new ListCourseStudentsQuery("is-101", DEC_1, DEC_10))).isEmpty();
        verifyNoInteractions(students);
    }

    @Test
    void rejectsAnInvertedRangeBeforeLookingForTheCourse() {
        assertThatThrownBy(() -> useCase.handle(new ListCourseStudentsQuery("is-101", DEC_10, DEC_1)))
                .isInstanceOf(InvalidDateRangeException.class)
                .hasMessage("La fecha inicial (from) no puede ser posterior a la final (to)");
        verify(courses, never()).findSummaryByCode(any());
    }

    @Test
    void failsWhenTheCourseDoesNotExist() {
        when(courses.findSummaryByCode("NO-1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.handle(new ListCourseStudentsQuery("NO-1", DEC_1, DEC_10)))
                .isInstanceOf(CourseNotFoundException.class);
        verify(enrollments, never()).findByCourseIdAssignedBetween(anyLong(), any(), any());
    }
}

package gt.edu.cunoc.academic.enrollments.features.liststudentcourses.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import gt.edu.cunoc.academic.courses.application.ICourseCatalog;
import gt.edu.cunoc.academic.courses.application.readmodel.CourseSummary;
import gt.edu.cunoc.academic.enrollments.application.exception.StudentNotFoundException;
import gt.edu.cunoc.academic.enrollments.application.port.out.IEnrollmentRepository;
import gt.edu.cunoc.academic.enrollments.domain.Enrollment;
import gt.edu.cunoc.academic.students.application.IStudentLookup;

class ListStudentCoursesUseCaseTest {

    private static final OffsetDateTime FIRST = OffsetDateTime.parse("2026-12-11T09:00:00-06:00");
    private static final OffsetDateTime SECOND = OffsetDateTime.parse("2026-12-11T10:00:00-06:00");

    private IStudentLookup students;
    private ICourseCatalog courses;
    private IEnrollmentRepository enrollments;
    private ListStudentCoursesUseCase useCase;

    @BeforeEach
    void setUp() {
        students = mock(IStudentLookup.class);
        courses = mock(ICourseCatalog.class);
        enrollments = mock(IEnrollmentRepository.class);
        useCase = new ListStudentCoursesUseCase(students, courses, enrollments);
    }

    @Test
    void listsTheCoursesInAssignmentOrder() {
        when(students.existsById(1L)).thenReturn(true);
        when(enrollments.findByStudentId(1L)).thenReturn(List.of(
                new Enrollment(10L, 1L, 5L, FIRST),
                new Enrollment(11L, 1L, 4L, SECOND)));
        when(courses.findSummariesByIds(List.of(5L, 4L))).thenReturn(List.of(
                new CourseSummary(4L, "MAT-1", "Matemática básica"),
                new CourseSummary(5L, "IS-101", "Introducción a la programación")));

        List<StudentCourseResult> result = useCase.handle(new ListStudentCoursesQuery(1L));

        assertThat(result).containsExactly(
                new StudentCourseResult(5L, "IS-101", "Introducción a la programación", FIRST),
                new StudentCourseResult(4L, "MAT-1", "Matemática básica", SECOND));
    }

    @Test
    void returnsAnEmptyListWhenTheStudentHasNoCourses() {
        when(students.existsById(1L)).thenReturn(true);
        when(enrollments.findByStudentId(1L)).thenReturn(List.of());

        assertThat(useCase.handle(new ListStudentCoursesQuery(1L))).isEmpty();
        verify(courses, never()).findSummariesByIds(any());
    }

    @Test
    void rejectsAMissingStudent() {
        when(students.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> useCase.handle(new ListStudentCoursesQuery(99L)))
                .isInstanceOf(StudentNotFoundException.class);
    }
}

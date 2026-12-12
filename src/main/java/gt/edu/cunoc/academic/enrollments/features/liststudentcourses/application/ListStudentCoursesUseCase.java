package gt.edu.cunoc.academic.enrollments.features.liststudentcourses.application;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import gt.edu.cunoc.academic.courses.application.ICourseCatalog;
import gt.edu.cunoc.academic.courses.application.readmodel.CourseSummary;
import gt.edu.cunoc.academic.enrollments.application.exception.StudentNotFoundException;
import gt.edu.cunoc.academic.enrollments.application.port.out.IEnrollmentRepository;
import gt.edu.cunoc.academic.enrollments.domain.Enrollment;
import gt.edu.cunoc.academic.students.application.IStudentLookup;

/** «Cursos del estudiante». Regla: el estudiante existe (404). Devuelve los cursos en orden de asignación. */
@Service
public class ListStudentCoursesUseCase {

    private final IStudentLookup students;
    private final ICourseCatalog courses;
    private final IEnrollmentRepository enrollments;

    public ListStudentCoursesUseCase(IStudentLookup students, ICourseCatalog courses,
            IEnrollmentRepository enrollments) {
        this.students = students;
        this.courses = courses;
        this.enrollments = enrollments;
    }

    @Transactional(readOnly = true)
    public List<StudentCourseResult> handle(ListStudentCoursesQuery query) {
        if (!students.existsById(query.studentId())) {
            throw new StudentNotFoundException();
        }
        List<Enrollment> assigned = enrollments.findByStudentId(query.studentId());
        if (assigned.isEmpty()) {
            return List.of();
        }
        Map<Long, CourseSummary> byId = courses.findSummariesByIds(
                        assigned.stream().map(Enrollment::courseId).toList()).stream()
                .collect(Collectors.toMap(CourseSummary::id, Function.identity()));
        return assigned.stream()
                .map(enrollment -> {
                    CourseSummary course = byId.get(enrollment.courseId());
                    return new StudentCourseResult(course.id(), course.code(), course.name(),
                            enrollment.assignedAt());
                })
                .toList();
    }
}

package gt.edu.cunoc.academic.enrollments.features.listcoursestudents.application;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import gt.edu.cunoc.academic.courses.application.ICourseCatalog;
import gt.edu.cunoc.academic.courses.application.readmodel.CourseSummary;
import gt.edu.cunoc.academic.enrollments.application.exception.CourseNotFoundException;
import gt.edu.cunoc.academic.enrollments.application.exception.InvalidDateRangeException;
import gt.edu.cunoc.academic.enrollments.application.port.out.IEnrollmentRepository;
import gt.edu.cunoc.academic.enrollments.domain.Enrollment;
import gt.edu.cunoc.academic.students.application.IStudentLookup;
import gt.edu.cunoc.academic.students.application.readmodel.StudentSummary;

/**
 * «Estudiantes asignados». Reglas, en orden: el rango no está invertido (400) y el curso existe (404). Devuelve los
 * estudiantes cuya fecha de asignación cae entre {@code from} y {@code to}, ambos días completos incluidos, en orden
 * de asignación. Las fechas se interpretan en la zona del reloj (America/Guatemala): el rango consultado es
 * {@code [from 00:00, to + 1 día 00:00)}.
 */
@Service
public class ListCourseStudentsUseCase {

    private final ICourseCatalog courses;
    private final IEnrollmentRepository enrollments;
    private final IStudentLookup students;
    private final ZoneId zone;

    public ListCourseStudentsUseCase(ICourseCatalog courses, IEnrollmentRepository enrollments,
            IStudentLookup students, Clock clock) {
        this.courses = courses;
        this.enrollments = enrollments;
        this.students = students;
        this.zone = clock.getZone();
    }

    @Transactional(readOnly = true)
    public List<CourseStudentResult> handle(ListCourseStudentsQuery query) {
        if (query.from().isAfter(query.to())) {
            throw new InvalidDateRangeException();
        }
        CourseSummary course = courses.findSummaryByCode(query.courseCode())
                .orElseThrow(CourseNotFoundException::new);

        OffsetDateTime from = query.from().atStartOfDay(zone).toOffsetDateTime();
        OffsetDateTime toExclusive = query.to().plusDays(1).atStartOfDay(zone).toOffsetDateTime();
        List<Enrollment> assigned = enrollments.findByCourseIdAssignedBetween(course.id(), from, toExclusive);
        if (assigned.isEmpty()) {
            return List.of();
        }

        Map<Long, StudentSummary> byId = students.findSummariesByIds(
                        assigned.stream().map(Enrollment::studentId).toList()).stream()
                .collect(Collectors.toMap(StudentSummary::id, Function.identity()));
        return assigned.stream()
                .map(enrollment -> {
                    StudentSummary student = byId.get(enrollment.studentId());
                    return new CourseStudentResult(student.id(), student.carne(), student.name(), student.email(),
                            enrollment.assignedAt());
                })
                .toList();
    }
}

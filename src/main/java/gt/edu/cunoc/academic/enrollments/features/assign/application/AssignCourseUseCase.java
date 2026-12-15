package gt.edu.cunoc.academic.enrollments.features.assign.application;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import gt.edu.cunoc.academic.courses.application.ICourseCatalog;
import gt.edu.cunoc.academic.courses.application.readmodel.CourseSummary;
import gt.edu.cunoc.academic.enrollments.application.exception.CourseAlreadyAssignedException;
import gt.edu.cunoc.academic.enrollments.application.exception.CourseFullException;
import gt.edu.cunoc.academic.enrollments.application.exception.CourseNotFoundException;
import gt.edu.cunoc.academic.enrollments.application.exception.StudentNotFoundException;
import gt.edu.cunoc.academic.enrollments.application.port.out.IEnrollmentRepository;
import gt.edu.cunoc.academic.enrollments.domain.Enrollment;
import gt.edu.cunoc.academic.students.application.IStudentLookup;

/**
 * «Asignar curso». Aplica las reglas en orden: el estudiante existe (404), el curso existe (404), el curso no está
 * repetido (409) y hay cupo (422). Recibe un Command y devuelve un Result: no conoce HTTP ni JPA.
 *
 * <p>Escribe en dos tablas dentro de una sola transacción: descuenta un lugar disponible del curso y registra la
 * asignación con su fecha. Si no hay cupo, falla antes de escribir; si algo falla después de descontar el lugar,
 * la transacción revierte ambas escrituras. Nunca queda un cambio parcial.
 */
@Service
public class AssignCourseUseCase {

    private final IStudentLookup students;
    private final ICourseCatalog courses;
    private final IEnrollmentRepository enrollments;
    private final Clock clock;

    public AssignCourseUseCase(IStudentLookup students, ICourseCatalog courses, IEnrollmentRepository enrollments,
            Clock clock) {
        this.students = students;
        this.courses = courses;
        this.enrollments = enrollments;
        this.clock = clock;
    }

    @Transactional
    public AssignCourseResult handle(AssignCourseCommand command) {
        if (!students.existsById(command.studentId())) {
            throw new StudentNotFoundException();
        }
        CourseSummary course = courses.findSummaryById(command.courseId())
                .orElseThrow(CourseNotFoundException::new);
        if (enrollments.existsByStudentIdAndCourseId(command.studentId(), command.courseId())) {
            throw new CourseAlreadyAssignedException();
        }
        if (!courses.reserveSeat(command.courseId())) {
            throw new CourseFullException();
        }
        // Si dos peticiones iguales llegan juntas, la restricción única hace fallar a una (409) y el lugar que
        // descontó se devuelve al revertirse su transacción.
        Enrollment saved = enrollments.save(
                Enrollment.assign(command.studentId(), command.courseId(),
                        OffsetDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS)));
        return new AssignCourseResult(saved.studentId(), saved.courseId(), course.code(), course.name(),
                saved.assignedAt());
    }
}

package gt.edu.cunoc.academic.enrollments.domain;

import java.time.OffsetDateTime;

/**
 * Asignación de un curso a un estudiante. Guarda los identificadores de los otros módulos, no sus objetos.
 */
public record Enrollment(Long id, long studentId, long courseId, OffsetDateTime assignedAt) {

    public static Enrollment assign(long studentId, long courseId, OffsetDateTime assignedAt) {
        return new Enrollment(null, studentId, courseId, assignedAt);
    }
}

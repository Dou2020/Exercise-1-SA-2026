package gt.edu.cunoc.academic.enrollments.infrastructure.persistence;

import java.time.OffsetDateTime;
import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import gt.edu.cunoc.academic.configuration.AcademicConfiguration;
import gt.edu.cunoc.academic.enrollments.application.exception.CourseAlreadyAssignedException;
import gt.edu.cunoc.academic.enrollments.application.port.out.IEnrollmentRepository;
import gt.edu.cunoc.academic.enrollments.domain.Enrollment;

/**
 * Las escrituras y las consultas simples usan JPA. La consulta por rango de fechas usa SQL explícito con
 * {@link JdbcClient} y parámetros con nombre ({@code :courseId}, {@code :from}, {@code :to}): el driver los envía
 * aparte del texto del SQL, así que ningún valor de la petición puede alterar la consulta.
 */
@Component
class EnrollmentPersistenceAdapter implements IEnrollmentRepository {

    private static final String ASSIGNED_BETWEEN = """
            select id, student_id, course_id, assigned_at
              from enrollment
             where course_id = :courseId
               and assigned_at >= :from
               and assigned_at < :to
             order by assigned_at, id
            """;

    private final EnrollmentJpaRepository enrollments;
    private final JdbcClient jdbc;

    EnrollmentPersistenceAdapter(EnrollmentJpaRepository enrollments, JdbcClient jdbc) {
        this.enrollments = enrollments;
        this.jdbc = jdbc;
    }

    @Override
    public boolean existsByStudentIdAndCourseId(long studentId, long courseId) {
        return enrollments.existsByStudentIdAndCourseId(studentId, courseId);
    }

    @Override
    public Enrollment save(Enrollment enrollment) {
        try {
            return EnrollmentJpaMapper.toDomain(enrollments.saveAndFlush(EnrollmentJpaMapper.toEntity(enrollment)));
        } catch (DataIntegrityViolationException ex) {
            throw new CourseAlreadyAssignedException();
        }
    }

    @Override
    public List<Enrollment> findByStudentId(long studentId) {
        return enrollments.findByStudentIdOrderByAssignedAtAscIdAsc(studentId).stream()
                .map(EnrollmentJpaMapper::toDomain)
                .toList();
    }

    @Override
    public List<Enrollment> findByCourseIdAssignedBetween(long courseId, OffsetDateTime from, OffsetDateTime to) {
        return jdbc.sql(ASSIGNED_BETWEEN)
                .param("courseId", courseId)
                .param("from", from)
                .param("to", to)
                .query((rs, rowNum) -> new Enrollment(
                        rs.getLong("id"),
                        rs.getLong("student_id"),
                        rs.getLong("course_id"),
                        rs.getObject("assigned_at", OffsetDateTime.class)
                                .atZoneSameInstant(AcademicConfiguration.ZONE).toOffsetDateTime()))
                .list();
    }
}

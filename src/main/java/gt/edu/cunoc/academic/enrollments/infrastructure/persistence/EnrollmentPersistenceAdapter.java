package gt.edu.cunoc.academic.enrollments.infrastructure.persistence;

import java.util.List;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;

import gt.edu.cunoc.academic.enrollments.application.exception.CourseAlreadyAssignedException;
import gt.edu.cunoc.academic.enrollments.application.port.out.IEnrollmentRepository;
import gt.edu.cunoc.academic.enrollments.domain.Enrollment;

@Component
class EnrollmentPersistenceAdapter implements IEnrollmentRepository {

    private final EnrollmentJpaRepository enrollments;

    EnrollmentPersistenceAdapter(EnrollmentJpaRepository enrollments) {
        this.enrollments = enrollments;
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
}

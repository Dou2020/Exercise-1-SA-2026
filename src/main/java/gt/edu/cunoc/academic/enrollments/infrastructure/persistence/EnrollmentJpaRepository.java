package gt.edu.cunoc.academic.enrollments.infrastructure.persistence;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface EnrollmentJpaRepository extends JpaRepository<EnrollmentJpaEntity, Long> {

    boolean existsByStudentIdAndCourseId(long studentId, long courseId);

    List<EnrollmentJpaEntity> findByStudentIdOrderByAssignedAtAscIdAsc(long studentId);
}

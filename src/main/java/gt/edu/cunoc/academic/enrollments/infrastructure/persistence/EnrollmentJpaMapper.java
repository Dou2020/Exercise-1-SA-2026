package gt.edu.cunoc.academic.enrollments.infrastructure.persistence;

import gt.edu.cunoc.academic.configuration.AcademicConfiguration;
import gt.edu.cunoc.academic.enrollments.domain.Enrollment;

final class EnrollmentJpaMapper {

    private EnrollmentJpaMapper() {
    }

    static EnrollmentJpaEntity toEntity(Enrollment enrollment) {
        return new EnrollmentJpaEntity(enrollment.id(), enrollment.studentId(), enrollment.courseId(),
                enrollment.assignedAt());
    }

    static Enrollment toDomain(EnrollmentJpaEntity entity) {
        return new Enrollment(entity.getId(), entity.getStudentId(), entity.getCourseId(),
                entity.getAssignedAt().atZoneSameInstant(AcademicConfiguration.ZONE).toOffsetDateTime());
    }
}

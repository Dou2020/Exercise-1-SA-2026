package gt.edu.cunoc.academic.enrollments.application.port.out;

import java.util.List;

import gt.edu.cunoc.academic.enrollments.domain.Enrollment;

public interface IEnrollmentRepository {

    boolean existsByStudentIdAndCourseId(long studentId, long courseId);

    /**
     * Guarda la asignación. Si la restricción única (estudiante, curso) falla por dos peticiones simultáneas, lanza
     * {@link gt.edu.cunoc.academic.enrollments.application.exception.CourseAlreadyAssignedException}.
     */
    Enrollment save(Enrollment enrollment);

    List<Enrollment> findByStudentId(long studentId);
}

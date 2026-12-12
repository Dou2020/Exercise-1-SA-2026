package gt.edu.cunoc.academic.courses.application.port.out;

import gt.edu.cunoc.academic.courses.domain.Course;

public interface ICourseRepository {

    boolean existsByCode(String code);

    /**
     * Guarda el curso. Si la restricción de unicidad del código falla (dos registros simultáneos),
     * lanza {@link gt.edu.cunoc.academic.courses.application.exception.DuplicateCourseCodeException}.
     */
    Course save(Course course);
}

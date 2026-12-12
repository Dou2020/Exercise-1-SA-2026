package gt.edu.cunoc.academic.courses.features.register.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import gt.edu.cunoc.academic.courses.application.exception.DuplicateCourseCodeException;
import gt.edu.cunoc.academic.courses.application.port.out.ICourseRepository;
import gt.edu.cunoc.academic.courses.domain.Course;

/** Reglas: el código es único; el cupo es mayor que cero (lo garantiza el dominio). */
@Service
public class RegisterCourseUseCase {

    private final ICourseRepository courses;

    public RegisterCourseUseCase(ICourseRepository courses) {
        this.courses = courses;
    }

    @Transactional
    public RegisterCourseResult handle(RegisterCourseCommand command) {
        Course course = Course.create(command.code(), command.name(), command.capacity());
        if (courses.existsByCode(course.code())) {
            throw new DuplicateCourseCodeException();
        }
        return RegisterCourseResult.from(courses.save(course));
    }
}

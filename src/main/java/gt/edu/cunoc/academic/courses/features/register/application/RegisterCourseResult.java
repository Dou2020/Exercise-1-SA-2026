package gt.edu.cunoc.academic.courses.features.register.application;

import gt.edu.cunoc.academic.courses.domain.Course;

public record RegisterCourseResult(long id, String code, String name, int capacity, int availableSeats) {

    static RegisterCourseResult from(Course course) {
        return new RegisterCourseResult(course.id(), course.code(), course.name(), course.capacity(),
                course.availableSeats());
    }
}

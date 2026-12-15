package gt.edu.cunoc.academic.courses.infrastructure.persistence;

import gt.edu.cunoc.academic.courses.application.readmodel.CourseSummary;
import gt.edu.cunoc.academic.courses.domain.Course;

final class CourseJpaMapper {

    private CourseJpaMapper() {
    }

    static CourseJpaEntity toEntity(Course course) {
        return new CourseJpaEntity(course.id(), course.code(), course.name(), course.capacity(),
                course.availableSeats());
    }

    static Course toDomain(CourseJpaEntity entity) {
        return new Course(entity.getId(), entity.getCode(), entity.getName(), entity.getCapacity(),
                entity.getAvailableSeats());
    }

    static CourseSummary toSummary(CourseJpaEntity entity) {
        return new CourseSummary(entity.getId(), entity.getCode(), entity.getName());
    }
}

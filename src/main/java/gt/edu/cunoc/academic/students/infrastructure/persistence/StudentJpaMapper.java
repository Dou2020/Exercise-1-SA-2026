package gt.edu.cunoc.academic.students.infrastructure.persistence;

import gt.edu.cunoc.academic.configuration.AcademicConfiguration;
import gt.edu.cunoc.academic.students.domain.Student;

final class StudentJpaMapper {

    private StudentJpaMapper() {
    }

    static StudentJpaEntity toEntity(Student student) {
        return new StudentJpaEntity(student.id(), student.carne(), student.name(), student.email(),
                student.registeredAt());
    }

    static Student toDomain(StudentJpaEntity entity) {
        return new Student(entity.getId(), entity.getCarne(), entity.getName(), entity.getEmail(),
                entity.getRegisteredAt().atZoneSameInstant(AcademicConfiguration.ZONE).toOffsetDateTime());
    }
}

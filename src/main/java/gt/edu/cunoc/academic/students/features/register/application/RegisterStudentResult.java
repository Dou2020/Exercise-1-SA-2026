package gt.edu.cunoc.academic.students.features.register.application;

import java.time.OffsetDateTime;

import gt.edu.cunoc.academic.students.domain.Student;

public record RegisterStudentResult(long id, String carne, String name, String email, OffsetDateTime registeredAt) {

    static RegisterStudentResult from(Student student) {
        return new RegisterStudentResult(student.id(), student.carne(), student.name(), student.email(),
                student.registeredAt());
    }
}

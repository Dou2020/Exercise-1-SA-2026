package gt.edu.cunoc.academic.students.features.register.application;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import gt.edu.cunoc.academic.students.application.exception.DuplicateCarneException;
import gt.edu.cunoc.academic.students.application.port.out.IStudentRepository;
import gt.edu.cunoc.academic.students.domain.Student;

/** Regla: el carné es único. */
@Service
public class RegisterStudentUseCase {

    private final IStudentRepository students;
    private final Clock clock;

    public RegisterStudentUseCase(IStudentRepository students, Clock clock) {
        this.students = students;
        this.clock = clock;
    }

    @Transactional
    public RegisterStudentResult handle(RegisterStudentCommand command) {
        Student student = Student.register(command.carne(), command.name(), command.email(),
                OffsetDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
        if (students.existsByCarne(student.carne())) {
            throw new DuplicateCarneException();
        }
        return RegisterStudentResult.from(students.save(student));
    }
}

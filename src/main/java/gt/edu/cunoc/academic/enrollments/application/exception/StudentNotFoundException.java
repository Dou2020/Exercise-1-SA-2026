package gt.edu.cunoc.academic.enrollments.application.exception;

import gt.edu.cunoc.academic.shared.errors.NotFoundException;

public class StudentNotFoundException extends NotFoundException {

    public StudentNotFoundException() {
        super("Estudiante no encontrado");
    }
}

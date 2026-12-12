package gt.edu.cunoc.academic.enrollments.application.exception;

import gt.edu.cunoc.academic.shared.errors.NotFoundException;

public class CourseNotFoundException extends NotFoundException {

    public CourseNotFoundException() {
        super("Curso no encontrado");
    }
}

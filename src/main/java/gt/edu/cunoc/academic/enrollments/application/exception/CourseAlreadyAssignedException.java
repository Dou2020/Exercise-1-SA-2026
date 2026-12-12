package gt.edu.cunoc.academic.enrollments.application.exception;

import gt.edu.cunoc.academic.shared.errors.ConflictException;

public class CourseAlreadyAssignedException extends ConflictException {

    public CourseAlreadyAssignedException() {
        super("El curso ya está asignado al estudiante");
    }
}

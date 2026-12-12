package gt.edu.cunoc.academic.courses.application.exception;

import gt.edu.cunoc.academic.shared.errors.ConflictException;

public class DuplicateCourseCodeException extends ConflictException {

    public DuplicateCourseCodeException() {
        super("Ya existe un curso con ese código");
    }
}

package gt.edu.cunoc.academic.enrollments.application.exception;

import gt.edu.cunoc.academic.shared.errors.BusinessRuleException;

public class CourseFullException extends BusinessRuleException {

    public CourseFullException() {
        super("El curso no tiene cupo disponible");
    }
}

package gt.edu.cunoc.academic.students.application.exception;

import gt.edu.cunoc.academic.shared.errors.ConflictException;

public class DuplicateCarneException extends ConflictException {

    public DuplicateCarneException() {
        super("Ya existe un estudiante con ese carné");
    }
}

package gt.edu.cunoc.academic.enrollments.application.exception;

import gt.edu.cunoc.academic.shared.errors.InvalidInputException;

/** El rango de fechas está invertido: es un error de forma de la petición (400), no del estado guardado. */
public class InvalidDateRangeException extends InvalidInputException {

    public InvalidDateRangeException() {
        super("La fecha inicial (from) no puede ser posterior a la final (to)");
    }
}

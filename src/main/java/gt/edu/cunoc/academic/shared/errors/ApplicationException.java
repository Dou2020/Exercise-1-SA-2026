package gt.edu.cunoc.academic.shared.errors;

/**
 * Error de aplicación. No conoce HTTP: el {@link GlobalExceptionHandler} traduce cada subtipo a un código de estado.
 */
public abstract class ApplicationException extends RuntimeException {

    protected ApplicationException(String message) {
        super(message);
    }
}

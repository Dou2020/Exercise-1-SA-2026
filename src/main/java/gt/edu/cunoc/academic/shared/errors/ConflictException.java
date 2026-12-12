package gt.edu.cunoc.academic.shared.errors;

/** La operación choca con el estado actual, por ejemplo un duplicado (409). */
public class ConflictException extends ApplicationException {

    public ConflictException(String message) {
        super(message);
    }
}

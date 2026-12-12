package gt.edu.cunoc.academic.shared.errors;

/** La entrada no tiene una forma válida y no la detectó Bean Validation (400). */
public class InvalidInputException extends ApplicationException {

    public InvalidInputException(String message) {
        super(message);
    }
}

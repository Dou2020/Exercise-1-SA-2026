package gt.edu.cunoc.academic.shared.errors;

/** El recurso pedido no existe (404). */
public class NotFoundException extends ApplicationException {

    public NotFoundException(String message) {
        super(message);
    }
}

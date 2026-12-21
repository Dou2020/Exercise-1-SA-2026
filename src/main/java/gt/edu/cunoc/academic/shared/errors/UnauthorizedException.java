package gt.edu.cunoc.academic.shared.errors;

/** Quien llama no está autenticado o sus credenciales no son válidas (401). */
public class UnauthorizedException extends ApplicationException {

    public UnauthorizedException(String message) {
        super(message);
    }
}

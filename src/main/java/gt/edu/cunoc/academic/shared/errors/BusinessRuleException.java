package gt.edu.cunoc.academic.shared.errors;

/** La petición está bien formada, pero viola otra regla de negocio, como un límite (422). */
public class BusinessRuleException extends ApplicationException {

    public BusinessRuleException(String message) {
        super(message);
    }
}

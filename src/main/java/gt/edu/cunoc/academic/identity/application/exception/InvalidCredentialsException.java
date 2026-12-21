package gt.edu.cunoc.academic.identity.application.exception;

import gt.edu.cunoc.academic.shared.errors.UnauthorizedException;

/** Mismo mensaje si el usuario no existe o la contraseña no coincide: no revela qué falló. */
public class InvalidCredentialsException extends UnauthorizedException {

    public InvalidCredentialsException() {
        super("Usuario o contraseña incorrectos");
    }
}

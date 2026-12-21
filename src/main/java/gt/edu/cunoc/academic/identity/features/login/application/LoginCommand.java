package gt.edu.cunoc.academic.identity.features.login.application;

/** Entrada del caso de uso «Iniciar sesión». No es el Request HTTP. */
public record LoginCommand(String username, String password) {

    /** Sin la contraseña en {@code toString}. */
    @Override
    public String toString() {
        return "LoginCommand[username=" + username + "]";
    }
}

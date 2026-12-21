package gt.edu.cunoc.academic.identity.domain;

/** Cuenta que puede iniciar sesión. Java puro: guarda el hash de la contraseña, nunca la contraseña. */
public record AppUser(Long id, String username, String passwordHash, Role role) {

    /** Crea una cuenta nueva, todavía sin id. */
    public static AppUser create(String username, String passwordHash, Role role) {
        return new AppUser(null, username.trim(), passwordHash, role);
    }

    /** Sin el hash en {@code toString}: un log accidental no lo expone. */
    @Override
    public String toString() {
        return "AppUser[id=" + id + ", username=" + username + ", role=" + role + "]";
    }
}

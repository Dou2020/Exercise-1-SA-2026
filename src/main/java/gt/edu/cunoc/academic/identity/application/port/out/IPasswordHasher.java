package gt.edu.cunoc.academic.identity.application.port.out;

import org.jspecify.annotations.Nullable;

/** La contraseña nunca se guarda: solo su hash adaptativo (BCrypt en el adaptador). */
public interface IPasswordHasher {

    String hash(String rawPassword);

    /**
     * {@code passwordHash} es {@code null} si la cuenta no existe: igual se compara (contra un hash ficticio) y devuelve
     * {@code false}, para que la respuesta tarde lo mismo y el tiempo no revele qué usuarios existen.
     */
    boolean matches(String rawPassword, @Nullable String passwordHash);
}

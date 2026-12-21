package gt.edu.cunoc.academic.identity.infrastructure.security;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

import gt.edu.cunoc.academic.identity.application.port.out.IPasswordHasher;

/** BCrypt: hash adaptativo con sal; comparar es lento a propósito. */
@Component
class BCryptPasswordHasher implements IPasswordHasher {

    private static final int MAX_PASSWORD_BYTES = 72; // BCrypt no admite más

    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    /** Hash de un valor aleatorio que nadie conoce: se compara contra él cuando la cuenta no existe. */
    private final String unknownUserHash = encoder.encode(UUID.randomUUID().toString());

    @Override
    public String hash(String rawPassword) {
        return encoder.encode(rawPassword);
    }

    @Override
    public boolean matches(String rawPassword, @Nullable String passwordHash) {
        // Ninguna cuenta tiene una contraseña de más de 72 bytes (el arranque la rechaza), y BCrypt no la admite.
        boolean admissible = rawPassword.getBytes(StandardCharsets.UTF_8).length <= MAX_PASSWORD_BYTES;
        if (passwordHash == null || !admissible) {
            encoder.matches(admissible ? rawPassword : "", unknownUserHash); // mismo costo que una cuenta real
            return false;
        }
        return encoder.matches(rawPassword, passwordHash);
    }
}

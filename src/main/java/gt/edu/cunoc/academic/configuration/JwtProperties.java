package gt.edu.cunoc.academic.configuration;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code academic.security.jwt.*}: JWT que emite y valida la propia API (HS256). {@code secret} viene de
 * {@code JWT_SECRET} y {@code ttl} de {@code JWT_TTL}. Un secreto de menos de 256 bits impide el arranque.
 *
 * @param secret clave HMAC compartida por el emisor y el validador; nunca se registra en el log
 * @param ttl vigencia de cada token
 */
@ConfigurationProperties("academic.security.jwt")
public record JwtProperties(String secret, Duration ttl) {

    /** Emisor de los tokens ({@code iss}); el validador rechaza cualquier otro. */
    public static final String ISSUER = "academic-api";

    private static final int MIN_SECRET_BYTES = 32;

    public JwtProperties {
        if (secret == null || secret.isBlank()) {
            throw new IllegalArgumentException("Falta JWT_SECRET (copie .env.example a .env)");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalArgumentException("JWT_SECRET debe tener al menos " + MIN_SECRET_BYTES
                    + " bytes (256 bits); genere uno con: openssl rand -base64 48");
        }
        if (ttl == null || ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("JWT_TTL debe ser una duración positiva, por ejemplo 30m");
        }
    }

    SecretKey key() {
        return new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    /** No muestra el secreto. */
    @Override
    public String toString() {
        return "JwtProperties[ttl=" + ttl + "]";
    }
}

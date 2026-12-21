package gt.edu.cunoc.academic.configuration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;

import org.junit.jupiter.api.Test;

class JwtPropertiesTest {

    private static final String SECRET_32_BYTES = "0123456789abcdef0123456789abcdef";

    @Test
    void acceptsASecretOfAtLeast256Bits() {
        JwtProperties properties = new JwtProperties(SECRET_32_BYTES, Duration.ofMinutes(30));

        assertThat(properties.key().getAlgorithm()).isEqualTo("HmacSHA256");
        assertThat(properties.toString()).doesNotContain(SECRET_32_BYTES);
    }

    @Test
    void rejectsAMissingOrShortSecret() {
        assertThatThrownBy(() -> new JwtProperties("", Duration.ofMinutes(30)))
                .hasMessageContaining("Falta JWT_SECRET");
        assertThatThrownBy(() -> new JwtProperties("change_me", Duration.ofMinutes(30)))
                .hasMessageContaining("al menos 32 bytes");
    }

    @Test
    void rejectsANonPositiveTtl() {
        assertThatThrownBy(() -> new JwtProperties(SECRET_32_BYTES, Duration.ZERO))
                .hasMessageContaining("JWT_TTL");
        assertThatThrownBy(() -> new JwtProperties(SECRET_32_BYTES, null))
                .hasMessageContaining("JWT_TTL");
    }
}

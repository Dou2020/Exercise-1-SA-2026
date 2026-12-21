package gt.edu.cunoc.academic.identity.features.seedstaff.startup;

import java.nio.charset.StandardCharsets;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code academic.staff.*}: las cuentas del personal, desde {@code APP_COORDINATOR_*} y {@code APP_ASSISTANT_*}
 * (.env o variables de entorno, nunca Git). Un valor ausente impide el arranque con un mensaje que nombra la variable.
 */
@ConfigurationProperties("academic.staff")
public record StaffAccountsProperties(Account coordinator, Account assistant) {

    private static final int MAX_USERNAME = 50;
    private static final int MAX_PASSWORD_BYTES = 72; // límite de BCrypt

    public StaffAccountsProperties {
        validate(coordinator, "APP_COORDINATOR");
        validate(assistant, "APP_ASSISTANT");
        if (coordinator.username().trim().equals(assistant.username().trim())) {
            throw new IllegalArgumentException("APP_COORDINATOR_USERNAME y APP_ASSISTANT_USERNAME deben ser distintos");
        }
    }

    public record Account(String username, String password) {

        /** Sin la contraseña en {@code toString}. */
        @Override
        public String toString() {
            return "Account[username=" + username + "]";
        }
    }

    private static void validate(Account account, String prefix) {
        if (account == null || isBlank(account.username())) {
            throw new IllegalArgumentException("Falta " + prefix + "_USERNAME (copie .env.example a .env)");
        }
        if (isBlank(account.password())) {
            throw new IllegalArgumentException("Falta " + prefix + "_PASSWORD (copie .env.example a .env)");
        }
        if (account.username().trim().length() > MAX_USERNAME) {
            throw new IllegalArgumentException(prefix + "_USERNAME admite como máximo " + MAX_USERNAME + " caracteres");
        }
        if (account.password().getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new IllegalArgumentException(prefix + "_PASSWORD admite como máximo " + MAX_PASSWORD_BYTES + " bytes");
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}

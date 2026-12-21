package gt.edu.cunoc.academic.identity.features.seedstaff.startup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import gt.edu.cunoc.academic.identity.features.seedstaff.startup.StaffAccountsProperties.Account;

class StaffAccountsPropertiesTest {

    private static final Account COORDINATOR = new Account("coordinador", "Clave.Coordinador");
    private static final Account ASSISTANT = new Account("asistente", "Clave.Asistente");

    @Test
    void acceptsTwoCompleteAccounts() {
        assertThat(new StaffAccountsProperties(COORDINATOR, ASSISTANT).assistant()).isEqualTo(ASSISTANT);
    }

    @Test
    void namesTheMissingVariable() {
        assertThatThrownBy(() -> new StaffAccountsProperties(new Account("", "x"), ASSISTANT))
                .hasMessageContaining("APP_COORDINATOR_USERNAME");
        assertThatThrownBy(() -> new StaffAccountsProperties(COORDINATOR, new Account("asistente", " ")))
                .hasMessageContaining("APP_ASSISTANT_PASSWORD");
        assertThatThrownBy(() -> new StaffAccountsProperties(COORDINATOR, null))
                .hasMessageContaining("APP_ASSISTANT_USERNAME");
    }

    @Test
    void rejectsPasswordsOverBcryptsLimitInBytes() {
        String seventyThreeBytes = "ñ".repeat(36) + "a"; // 36 × 2 bytes + 1

        assertThatThrownBy(() -> new StaffAccountsProperties(COORDINATOR, new Account("asistente", seventyThreeBytes)))
                .hasMessageContaining("72 bytes");
    }

    @Test
    void rejectsTheSameUsernameForBothRoles() {
        assertThatThrownBy(() -> new StaffAccountsProperties(COORDINATOR, new Account(" coordinador", "otra")))
                .hasMessageContaining("deben ser distintos");
    }

    @Test
    void neverPrintsThePassword() {
        assertThat(COORDINATOR.toString()).doesNotContain("Clave");
    }
}

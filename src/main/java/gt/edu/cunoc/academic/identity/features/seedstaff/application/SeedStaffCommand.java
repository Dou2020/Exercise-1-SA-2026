package gt.edu.cunoc.academic.identity.features.seedstaff.application;

import java.util.List;

import gt.edu.cunoc.academic.identity.domain.Role;

/** Cuentas del personal que deben existir. Viene de la configuración, no de HTTP. */
public record SeedStaffCommand(List<StaffAccount> accounts) {

    public record StaffAccount(Role role, String username, String password) {

        /** Sin la contraseña en {@code toString}. */
        @Override
        public String toString() {
            return "StaffAccount[role=" + role + ", username=" + username + "]";
        }
    }
}

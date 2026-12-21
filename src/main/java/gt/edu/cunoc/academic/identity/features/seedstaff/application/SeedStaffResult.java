package gt.edu.cunoc.academic.identity.features.seedstaff.application;

import java.util.List;

import gt.edu.cunoc.academic.identity.domain.Role;

/** Roles de las cuentas que se crearon en esta ejecución (vacío si ya existían todas). */
public record SeedStaffResult(List<Role> created) {
}

package gt.edu.cunoc.academic.identity.domain;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Rol de una cuenta y los permisos que concede. Es el único lugar que relaciona roles con permisos: los endpoints
 * exigen permisos, así que mover un permiso de rol no cambia la cadena de seguridad.
 */
public enum Role {

    /** Coordinación académica: registra cursos, estudiantes y asignaciones. */
    COORDINATOR(EnumSet.allOf(Permission.class)),

    /** Asistente de control académico: registra estudiantes y asignaciones, pero no crea cursos. */
    ASSISTANT(EnumSet.of(Permission.STUDENTS_WRITE, Permission.ENROLLMENTS_WRITE));

    private final Set<Permission> permissions;

    Role(Set<Permission> permissions) {
        this.permissions = Collections.unmodifiableSet(permissions);
    }

    public Set<Permission> permissions() {
        return permissions;
    }

    public boolean grants(Permission permission) {
        return permissions.contains(permission);
    }
}

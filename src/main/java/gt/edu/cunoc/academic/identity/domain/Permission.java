package gt.edu.cunoc.academic.identity.domain;

/**
 * Permiso sobre una operación. Su {@link #value()} es la autoridad que viaja en el claim {@code permissions} del JWT y
 * la que exige {@code hasAuthority(...)} en la cadena de seguridad.
 */
public enum Permission {

    COURSES_WRITE("courses:write"),
    STUDENTS_WRITE("students:write"),
    ENROLLMENTS_WRITE("enrollments:write");

    private final String value;

    Permission(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }
}

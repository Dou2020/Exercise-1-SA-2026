package gt.edu.cunoc.academic.students.domain;

import java.time.OffsetDateTime;
import java.util.Locale;

/** Estudiante inscrito. Java puro: no depende de JPA ni de HTTP. */
public record Student(Long id, String carne, String name, String email, OffsetDateTime registeredAt) {

    /** Crea un estudiante nuevo con el nombre sin espacios alrededor y el correo en minúsculas. */
    public static Student register(String carne, String name, String email, OffsetDateTime registeredAt) {
        return new Student(null, carne.trim(), name.trim(), email.trim().toLowerCase(Locale.ROOT), registeredAt);
    }
}

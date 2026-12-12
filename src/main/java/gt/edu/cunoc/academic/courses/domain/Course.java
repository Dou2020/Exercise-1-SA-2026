package gt.edu.cunoc.academic.courses.domain;

import java.util.Locale;

import gt.edu.cunoc.academic.shared.errors.InvalidInputException;

/** Curso con cupo. Java puro: no depende de JPA ni de HTTP. */
public record Course(Long id, String code, String name, int capacity, int enrolledCount) {

    public Course {
        if (capacity <= 0) {
            throw new InvalidInputException("El cupo debe ser mayor que cero");
        }
        if (enrolledCount < 0 || enrolledCount > capacity) {
            throw new IllegalStateException("Los cupos ocupados deben estar entre 0 y el cupo del curso");
        }
    }

    /** Crea un curso nuevo, sin asignaciones, con el código en mayúsculas y sin espacios alrededor. */
    public static Course create(String code, String name, int capacity) {
        return new Course(null, code.trim().toUpperCase(Locale.ROOT), name.trim(), capacity, 0);
    }

    public int availableSeats() {
        return capacity - enrolledCount;
    }
}

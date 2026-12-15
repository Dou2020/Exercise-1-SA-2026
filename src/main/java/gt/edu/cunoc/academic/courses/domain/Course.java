package gt.edu.cunoc.academic.courses.domain;

import java.util.Locale;

import gt.edu.cunoc.academic.shared.errors.InvalidInputException;

/** Curso con cupo. Java puro: no depende de JPA ni de HTTP. */
public record Course(Long id, String code, String name, int capacity, int availableSeats) {

    public Course {
        if (capacity <= 0) {
            throw new InvalidInputException("El cupo debe ser mayor que cero");
        }
        if (availableSeats < 0 || availableSeats > capacity) {
            throw new IllegalStateException("Los lugares disponibles deben estar entre 0 y el cupo del curso");
        }
    }

    /** Crea un curso nuevo, sin asignaciones (todo su cupo disponible), con el código normalizado. */
    public static Course create(String code, String name, int capacity) {
        return new Course(null, normalizeCode(code), name.trim(), capacity, capacity);
    }

    /** El código es único sin distinguir mayúsculas: se guarda y se busca en mayúsculas, sin espacios alrededor. */
    public static String normalizeCode(String code) {
        return code.trim().toUpperCase(Locale.ROOT);
    }
}

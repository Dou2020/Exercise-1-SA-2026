package gt.edu.cunoc.academic.courses.features.register.application;

/** Entrada del caso de uso «Registrar curso». No es el Request HTTP. */
public record RegisterCourseCommand(String code, String name, int capacity) {
}

package gt.edu.cunoc.academic.students.features.register.application;

/** Entrada del caso de uso «Registrar estudiante». No es el Request HTTP. */
public record RegisterStudentCommand(String carne, String name, String email) {
}

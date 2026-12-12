package gt.edu.cunoc.academic.enrollments.features.assign.application;

/** Entrada del caso de uso «Asignar curso». No contiene tipos HTTP: el id de la ruta llega como un dato más. */
public record AssignCourseCommand(long studentId, long courseId) {
}

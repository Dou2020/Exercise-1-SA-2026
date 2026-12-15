package gt.edu.cunoc.academic.enrollments.features.listcoursestudents.application;

import java.time.LocalDate;

/** Curso por código y rango de fechas de asignación, ambos días incluidos, en hora de Guatemala. */
public record ListCourseStudentsQuery(String courseCode, LocalDate from, LocalDate to) {
}

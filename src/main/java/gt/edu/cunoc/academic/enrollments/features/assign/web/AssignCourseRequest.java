package gt.edu.cunoc.academic.enrollments.features.assign.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AssignCourseRequest(
        @NotNull(message = "El curso es obligatorio")
        @Positive(message = "El id del curso debe ser un entero positivo")
        Long courseId) {
}

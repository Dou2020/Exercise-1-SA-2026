package gt.edu.cunoc.academic.courses.features.register.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Validación de forma. «El cupo es mayor que cero» es un rango, así que se valida aquí y responde 400. */
public record RegisterCourseRequest(
        @NotNull(message = "El código es obligatorio")
        @Pattern(regexp = "[A-Za-z0-9-]{1,20}",
                message = "El código admite solo letras, dígitos y guiones, hasta 20 caracteres")
        String code,

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 120, message = "El nombre admite como máximo 120 caracteres")
        String name,

        @NotNull(message = "El cupo es obligatorio")
        @Positive(message = "El cupo debe ser mayor que cero")
        Integer capacity) {
}

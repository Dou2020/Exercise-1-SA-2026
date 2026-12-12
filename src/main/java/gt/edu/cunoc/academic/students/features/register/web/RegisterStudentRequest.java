package gt.edu.cunoc.academic.students.features.register.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Validación de forma: obligatorios, longitudes y formatos. La unicidad del carné la revisa el caso de uso. */
public record RegisterStudentRequest(
        @NotNull(message = "El carné es obligatorio")
        @Pattern(regexp = "\\d{9}", message = "El carné debe tener exactamente 9 dígitos")
        String carne,

        @NotBlank(message = "El nombre es obligatorio")
        @Size(max = 120, message = "El nombre admite como máximo 120 caracteres")
        String name,

        @NotBlank(message = "El correo es obligatorio")
        @Email(message = "El correo no tiene un formato válido")
        @Size(max = 254, message = "El correo admite como máximo 254 caracteres")
        String email) {
}

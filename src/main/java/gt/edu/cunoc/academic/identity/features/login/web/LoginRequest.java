package gt.edu.cunoc.academic.identity.features.login.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Validación de forma. Las credenciales las revisa el caso de uso. */
public record LoginRequest(
        @NotBlank(message = "El usuario es obligatorio")
        @Size(max = 50, message = "El usuario admite como máximo 50 caracteres")
        String username,

        @NotBlank(message = "La contraseña es obligatoria")
        @Size(max = 72, message = "La contraseña admite como máximo 72 caracteres")
        String password) {

    /** Sin la contraseña en {@code toString}: un log accidental no la expone. */
    @Override
    public String toString() {
        return "LoginRequest[username=" + username + "]";
    }
}

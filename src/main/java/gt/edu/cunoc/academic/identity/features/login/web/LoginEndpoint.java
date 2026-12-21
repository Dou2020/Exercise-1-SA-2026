package gt.edu.cunoc.academic.identity.features.login.web;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import gt.edu.cunoc.academic.identity.features.login.application.LoginUseCase;
import jakarta.validation.Valid;

/** POST /api/auth/login. Única escritura pública: la cadena de seguridad la deja pasar sin token. */
@RestController
public class LoginEndpoint {

    private final LoginUseCase useCase;

    public LoginEndpoint(LoginUseCase useCase) {
        this.useCase = useCase;
    }

    @PostMapping(path = "/api/auth/login", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public LoginResponse handle(@Valid @RequestBody LoginRequest request) {
        return LoginWebMapper.toResponse(useCase.handle(LoginWebMapper.toCommand(request)));
    }
}

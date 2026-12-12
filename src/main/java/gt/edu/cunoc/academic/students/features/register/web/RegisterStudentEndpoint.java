package gt.edu.cunoc.academic.students.features.register.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import gt.edu.cunoc.academic.students.features.register.application.RegisterStudentUseCase;
import jakarta.validation.Valid;

/** POST /api/students. Solo traduce HTTP: las reglas viven en el caso de uso. */
@RestController
public class RegisterStudentEndpoint {

    private final RegisterStudentUseCase useCase;

    public RegisterStudentEndpoint(RegisterStudentUseCase useCase) {
        this.useCase = useCase;
    }

    @PostMapping(path = "/api/students", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RegisterStudentResponse> handle(@Valid @RequestBody RegisterStudentRequest request) {
        var result = useCase.handle(RegisterStudentWebMapper.toCommand(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(RegisterStudentWebMapper.toResponse(result));
    }
}

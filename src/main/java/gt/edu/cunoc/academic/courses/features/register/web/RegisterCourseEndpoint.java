package gt.edu.cunoc.academic.courses.features.register.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import gt.edu.cunoc.academic.courses.features.register.application.RegisterCourseUseCase;
import jakarta.validation.Valid;

/** POST /api/courses. Solo traduce HTTP: las reglas viven en el caso de uso. */
@RestController
public class RegisterCourseEndpoint {

    private final RegisterCourseUseCase useCase;

    public RegisterCourseEndpoint(RegisterCourseUseCase useCase) {
        this.useCase = useCase;
    }

    @PostMapping(path = "/api/courses", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RegisterCourseResponse> handle(@Valid @RequestBody RegisterCourseRequest request) {
        var result = useCase.handle(RegisterCourseWebMapper.toCommand(request));
        return ResponseEntity.status(HttpStatus.CREATED).body(RegisterCourseWebMapper.toResponse(result));
    }
}

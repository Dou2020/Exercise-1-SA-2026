package gt.edu.cunoc.academic.enrollments.features.assign.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import gt.edu.cunoc.academic.enrollments.features.assign.application.AssignCourseUseCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

/**
 * POST /api/students/{id}/courses. Traduce HTTP (ruta, cuerpo, 201) a un {@code AssignCourseCommand}; no aplica
 * reglas de negocio ni toca repositorios.
 */
@RestController
public class AssignCourseEndpoint {

    private final AssignCourseUseCase useCase;

    public AssignCourseEndpoint(AssignCourseUseCase useCase) {
        this.useCase = useCase;
    }

    @PostMapping(path = "/api/students/{id}/courses", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<AssignCourseResponse> handle(
            @PathVariable("id") @Positive(message = "El id del estudiante debe ser un entero positivo") long id,
            @Valid @RequestBody AssignCourseRequest request) {
        var result = useCase.handle(AssignCourseWebMapper.toCommand(id, request));
        return ResponseEntity.status(HttpStatus.CREATED).body(AssignCourseWebMapper.toResponse(result));
    }
}

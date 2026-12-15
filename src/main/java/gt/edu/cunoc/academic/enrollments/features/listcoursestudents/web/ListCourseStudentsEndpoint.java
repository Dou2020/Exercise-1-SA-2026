package gt.edu.cunoc.academic.enrollments.features.listcoursestudents.web;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import gt.edu.cunoc.academic.enrollments.features.listcoursestudents.application.ListCourseStudentsUseCase;
import jakarta.validation.constraints.Pattern;

/**
 * GET /api/courses/{code}/students?from=AAAA-MM-DD&amp;to=AAAA-MM-DD. Valida la forma (código y fechas ISO, ambas
 * obligatorias) y delega en el caso de uso.
 */
@RestController
public class ListCourseStudentsEndpoint {

    private final ListCourseStudentsUseCase useCase;

    public ListCourseStudentsEndpoint(ListCourseStudentsUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping(path = "/api/courses/{code}/students", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<CourseStudentResponse> handle(
            @PathVariable("code")
            @Pattern(regexp = "^[A-Za-z0-9-]{1,20}$",
                    message = "El código solo admite letras, dígitos y guiones, hasta 20")
            String code,
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return useCase.handle(ListCourseStudentsWebMapper.toQuery(code, from, to)).stream()
                .map(ListCourseStudentsWebMapper::toResponse)
                .toList();
    }
}

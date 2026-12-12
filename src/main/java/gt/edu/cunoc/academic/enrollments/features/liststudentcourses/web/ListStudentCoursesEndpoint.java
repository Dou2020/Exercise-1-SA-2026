package gt.edu.cunoc.academic.enrollments.features.liststudentcourses.web;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import gt.edu.cunoc.academic.enrollments.features.liststudentcourses.application.ListStudentCoursesUseCase;
import jakarta.validation.constraints.Positive;

/** GET /api/students/{id}/courses. */
@RestController
public class ListStudentCoursesEndpoint {

    private final ListStudentCoursesUseCase useCase;

    public ListStudentCoursesEndpoint(ListStudentCoursesUseCase useCase) {
        this.useCase = useCase;
    }

    @GetMapping(path = "/api/students/{id}/courses", produces = MediaType.APPLICATION_JSON_VALUE)
    public List<StudentCourseResponse> handle(
            @PathVariable("id") @Positive(message = "El id del estudiante debe ser un entero positivo") long id) {
        return useCase.handle(ListStudentCoursesWebMapper.toQuery(id)).stream()
                .map(ListStudentCoursesWebMapper::toResponse)
                .toList();
    }
}

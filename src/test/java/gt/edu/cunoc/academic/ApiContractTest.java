package gt.edu.cunoc.academic;

import static gt.edu.cunoc.academic.TestTokens.coordinator;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

/**
 * Prueba el contrato HTTP de punta a punta sobre PostgreSQL (Testcontainers): códigos de estado, cuerpos de éxito y
 * Problem Details.
 * Cada prueba crea sus propios datos con carnés y códigos únicos. Las peticiones llegan autenticadas como
 * coordinador ({@link TestTokens#coordinator()}, todos los permisos); la seguridad se prueba en
 * {@link SecurityIntegrationTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ApiContractTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();
    private static final MediaType PROBLEM = MediaType.APPLICATION_PROBLEM_JSON;

    @Autowired
    MockMvc mvc;
    @Autowired
    JdbcClient jdbc;

    @Nested
    class RegisterStudent {

        @Test
        void returns201WithTheStudent() throws Exception {
            String carne = nextCarne();
            postJson("/api/students", """
                    {"carne": "%s", "name": " Ana López ", "email": "Ana.Lopez@Ejemplo.com"}
                    """.formatted(carne))
                    .andExpect(status().isCreated())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.id").isNumber())
                    .andExpect(jsonPath("$.carne").value(carne))
                    .andExpect(jsonPath("$.name").value("Ana López"))
                    .andExpect(jsonPath("$.email").value("ana.lopez@ejemplo.com"))
                    .andExpect(jsonPath("$.registeredAt").isString());
        }

        @Test
        void returns400WithOneErrorPerInvalidField() throws Exception {
            postJson("/api/students", """
                    {"carne": "12-34", "name": "", "email": "no-es-correo"}
                    """)
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.title").value("Solicitud inválida"))
                    .andExpect(jsonPath("$.detail").value("La solicitud tiene campos inválidos"))
                    .andExpect(jsonPath("$.instance").value("/api/students"))
                    .andExpect(jsonPath("$.errors", hasSize(3)))
                    .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("carne", "email", "name")))
                    .andExpect(jsonPath("$.errors[*].message", containsInAnyOrder(
                            "El carné debe tener exactamente 9 dígitos",
                            "El correo no tiene un formato válido",
                            "El nombre es obligatorio")));
        }

        @Test
        void returns409WhenTheCarneIsAlreadyRegistered() throws Exception {
            String carne = nextCarne();
            registerStudent(carne);

            postJson("/api/students", studentJson(carne))
                    .andExpect(status().isConflict())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.title").value("Conflicto con el estado actual"))
                    .andExpect(jsonPath("$.detail").value("Ya existe un estudiante con ese carné"));
        }

        @Test
        void returns400WhenTheJsonIsMalformed() throws Exception {
            postJson("/api/students", "{\"carne\": ")
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.detail")
                            .value("El cuerpo de la solicitud no es un JSON válido o tiene tipos incorrectos"));
        }

        @Test
        void returns415WhenTheBodyIsNotJson() throws Exception {
            mvc.perform(post("/api/students").with(coordinator()).contentType(MediaType.TEXT_PLAIN).content("hola"))
                    .andExpect(status().isUnsupportedMediaType())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.title").value("Tipo de contenido no compatible"));
        }

        @Test
        void returns406WhenTheClientOnlyAcceptsXml() throws Exception {
            mvc.perform(post("/api/students").with(coordinator()).contentType(MediaType.APPLICATION_JSON)
                            .accept(MediaType.APPLICATION_XML).content(studentJson(nextCarne())))
                    .andExpect(status().isNotAcceptable());
        }
    }

    @Nested
    class RegisterCourse {

        @Test
        void returns201WithAllSeatsAvailable() throws Exception {
            String code = nextCode();
            postJson("/api/courses", """
                    {"code": "%s", "name": "Programación", "capacity": 25}
                    """.formatted(code.toLowerCase()))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").value(code))
                    .andExpect(jsonPath("$.capacity").value(25))
                    .andExpect(jsonPath("$.availableSeats").value(25));
        }

        @Test
        void returns400WhenTheCapacityIsNotGreaterThanZero() throws Exception {
            postJson("/api/courses", """
                    {"code": "%s", "name": "Programación", "capacity": 0}
                    """.formatted(nextCode()))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.errors[0].field").value("capacity"))
                    .andExpect(jsonPath("$.errors[0].message").value("El cupo debe ser mayor que cero"));
        }

        @Test
        void returns409WhenTheCodeIsAlreadyRegisteredIgnoringCase() throws Exception {
            String code = nextCode();
            registerCourse(code, 5);

            postJson("/api/courses", """
                    {"code": "%s", "name": "Otro", "capacity": 5}
                    """.formatted(code.toLowerCase()))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value("Ya existe un curso con ese código"));
        }
    }

    @Nested
    class AssignCourse {

        @Test
        void returns201AndTheCourseAppearsInTheStudentList() throws Exception {
            long student = registerStudent(nextCarne());
            String code = nextCode();
            long course = registerCourse(code, 2);

            assign(student, course)
                    .andExpect(status().isCreated())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.studentId").value(student))
                    .andExpect(jsonPath("$.courseId").value(course))
                    .andExpect(jsonPath("$.courseCode").value(code))
                    .andExpect(jsonPath("$.courseName").value("Curso " + code))
                    .andExpect(jsonPath("$.assignedAt").isString());

            mvc.perform(get("/api/students/{id}/courses", student).with(coordinator()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].courseId").value(course))
                    .andExpect(jsonPath("$[0].code").value(code));
        }

        @Test
        void returns404WhenTheStudentDoesNotExist() throws Exception {
            long course = registerCourse(nextCode(), 2);

            assign(999_999, course)
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.title").value("Recurso no encontrado"))
                    .andExpect(jsonPath("$.detail").value("Estudiante no encontrado"));
        }

        @Test
        void returns404WhenTheCourseDoesNotExist() throws Exception {
            long student = registerStudent(nextCarne());

            assign(student, 999_999)
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.detail").value("Curso no encontrado"));
        }

        @Test
        void returns409WhenTheCourseIsAlreadyAssigned() throws Exception {
            long student = registerStudent(nextCarne());
            long course = registerCourse(nextCode(), 2);
            assign(student, course).andExpect(status().isCreated());

            assign(student, course)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.detail").value("El curso ya está asignado al estudiante"));
        }

        @Test
        void returns422WhenTheCourseIsFull() throws Exception {
            long course = registerCourse(nextCode(), 1);
            assign(registerStudent(nextCarne()), course).andExpect(status().isCreated());

            assign(registerStudent(nextCarne()), course)
                    .andExpect(status().isUnprocessableContent())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.title").value("Regla de negocio incumplida"))
                    .andExpect(jsonPath("$.detail").value("El curso no tiene cupo disponible"));
        }

        @Test
        void returns400WhenTheCourseIdIsMissing() throws Exception {
            long student = registerStudent(nextCarne());

            postJson("/api/students/" + student + "/courses", "{}")
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.errors[0].field").value("courseId"))
                    .andExpect(jsonPath("$.errors[0].message").value("El curso es obligatorio"));
        }

        @Test
        void returns400WhenTheStudentIdIsNotPositive() throws Exception {
            postJson("/api/students/-1/courses", "{\"courseId\": 1}")
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.errors[0].field").value("id"))
                    .andExpect(jsonPath("$.errors[0].message")
                            .value("El id del estudiante debe ser un entero positivo"));
        }
    }

    @Nested
    class ListStudentCourses {

        @Test
        void returnsAnEmptyListForAStudentWithoutCourses() throws Exception {
            long student = registerStudent(nextCarne());

            mvc.perform(get("/api/students/{id}/courses", student).with(coordinator()))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        void returns404WhenTheStudentDoesNotExist() throws Exception {
            mvc.perform(get("/api/students/{id}/courses", 999_999).with(coordinator()))
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.detail").value("Estudiante no encontrado"))
                    .andExpect(jsonPath("$.instance").value("/api/students/999999/courses"));
        }

        @Test
        void returns400WhenTheIdIsNotANumber() throws Exception {
            mvc.perform(get("/api/students/abc/courses").with(coordinator()))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.errors[0].field").value("id"))
                    .andExpect(jsonPath("$.errors[0].message").value("Tiene un formato inválido"));
        }
    }

    /**
     * La fecha de asignación la fija el servidor con su reloj. Para probar los bordes del rango, cada prueba inserta
     * asignaciones con fechas conocidas directamente en la tabla (los estudiantes y cursos se crean por la API).
     */
    @Nested
    class ListCourseStudents {

        @Test
        void returnsTheStudentsAssignedWithinTheRangeWithBothDaysIncluded() throws Exception {
            String code = nextCode();
            long course = registerCourse(code, 10);
            long otherCourse = registerCourse(nextCode(), 10);
            String firstCarne = nextCarne();
            String lastCarne = nextCarne();
            long dayBefore = registerStudent(nextCarne());
            long first = registerStudent(firstCarne);
            long last = registerStudent(lastCarne);
            long dayAfter = registerStudent(nextCarne());
            enroll(dayBefore, course, "2026-11-30T23:59:59-06:00");
            enroll(last, course, "2026-12-10T23:59:59-06:00");
            enroll(first, course, "2026-12-01T00:00:00-06:00");
            enroll(dayAfter, course, "2026-12-11T00:00:00-06:00");
            enroll(dayBefore, otherCourse, "2026-12-05T12:00:00-06:00");

            listCourseStudents(code.toLowerCase(), "2026-12-01", "2026-12-10")
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$", hasSize(2)))
                    .andExpect(jsonPath("$[0].studentId").value(first))
                    .andExpect(jsonPath("$[0].carne").value(firstCarne))
                    .andExpect(jsonPath("$[0].name").value("Estudiante " + firstCarne))
                    .andExpect(jsonPath("$[0].email").value("e" + firstCarne + "@ejemplo.com"))
                    .andExpect(jsonPath("$[0].assignedAt").value("2026-12-01T00:00:00-06:00"))
                    .andExpect(jsonPath("$[1].studentId").value(last))
                    .andExpect(jsonPath("$[1].carne").value(lastCarne))
                    .andExpect(jsonPath("$[1].assignedAt").value("2026-12-10T23:59:59-06:00"));
        }

        @Test
        void comparesTheDatesInGuatemalaTime() throws Exception {
            String code = nextCode();
            long course = registerCourse(code, 10);
            long student = registerStudent(nextCarne());
            // 03:00 UTC del 11 de diciembre son las 21:00 del 10 de diciembre en Guatemala.
            enroll(student, course, "2026-12-11T03:00:00Z");

            listCourseStudents(code, "2026-12-10", "2026-12-10")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)))
                    .andExpect(jsonPath("$[0].assignedAt").value("2026-12-10T21:00:00-06:00"));
            listCourseStudents(code, "2026-12-11", "2026-12-11")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        void returnsAnEmptyListWhenNobodyWasAssignedInTheRange() throws Exception {
            String code = nextCode();
            registerCourse(code, 10);

            listCourseStudents(code, "2026-01-01", "2026-01-31")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(0)));
        }

        @Test
        void returns404WhenTheCourseDoesNotExist() throws Exception {
            listCourseStudents("NO-EXISTE-1", "2026-12-01", "2026-12-10")
                    .andExpect(status().isNotFound())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.detail").value("Curso no encontrado"))
                    .andExpect(jsonPath("$.instance").value("/api/courses/NO-EXISTE-1/students"));
        }

        @Test
        void returns400WhenFromIsAfterToEvenIfTheCourseDoesNotExist() throws Exception {
            listCourseStudents("NO-EXISTE-1", "2026-12-10", "2026-12-01")
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.title").value("Solicitud inválida"))
                    .andExpect(jsonPath("$.detail")
                            .value("La fecha inicial (from) no puede ser posterior a la final (to)"));
        }

        @Test
        void returns400WhenADateIsMissing() throws Exception {
            mvc.perform(get("/api/courses/{code}/students", "IS-101").with(coordinator()).param("from", "2026-12-01"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.errors[0].field").value("to"))
                    .andExpect(jsonPath("$.errors[0].message").value("Es obligatorio"));
        }

        @Test
        void returns400WhenADateIsNotAnIsoDate() throws Exception {
            listCourseStudents("IS-101", "01/12/2026", "2026-12-10")
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.errors[0].field").value("from"))
                    .andExpect(jsonPath("$.errors[0].message").value("Tiene un formato inválido"));
            listCourseStudents("IS-101", "2026-12-01", "2026-02-30")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("to"));
        }

        @Test
        void rejectsSqlInjectionAttemptsAsInvalidInput() throws Exception {
            String code = nextCode();
            long course = registerCourse(code, 10);
            enroll(registerStudent(nextCarne()), course, "2026-12-05T10:00:00-06:00");

            listCourseStudents(code, "2026-12-01' OR '1'='1", "2026-12-10")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("from"));
            listCourseStudents(code, "2026-12-01", "2026-12-10'; DROP TABLE enrollment; --")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("to"));
            listCourseStudents(code + "' OR '1'='1", "2026-12-01", "2026-12-10")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("code"));

            // Nada se alteró: la misma consulta con valores válidos sigue respondiendo lo esperado.
            listCourseStudents(code, "2026-12-01", "2026-12-10")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$", hasSize(1)));
        }
    }

    @Test
    void unknownRoutesAlsoAnswerWithProblemDetails() throws Exception {
        mvc.perform(get("/api/no-existe").with(coordinator()))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(PROBLEM))
                .andExpect(jsonPath("$.detail").value("La ruta solicitada no existe"));
    }

    // ---------------------------------------------------------------- utilidades

    private ResultActions postJson(String uri, String json) throws Exception {
        return mvc.perform(post(uri).with(coordinator()).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions listCourseStudents(String code, String from, String to) throws Exception {
        return mvc.perform(get("/api/courses/{code}/students", code).with(coordinator())
                .param("from", from).param("to", to));
    }

    private void enroll(long studentId, long courseId, String assignedAt) {
        jdbc.sql("insert into enrollment (student_id, course_id, assigned_at) values (:student, :course, :at)")
                .param("student", studentId)
                .param("course", courseId)
                .param("at", OffsetDateTime.parse(assignedAt))
                .update();
    }

    private ResultActions assign(long studentId, long courseId) throws Exception {
        return postJson("/api/students/" + studentId + "/courses", "{\"courseId\": " + courseId + "}");
    }

    private long registerStudent(String carne) throws Exception {
        String body = postJson("/api/students", studentJson(carne))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long registerCourse(String code, int capacity) throws Exception {
        String body = postJson("/api/courses", """
                {"code": "%s", "name": "Curso %s", "capacity": %d}
                """.formatted(code, code, capacity))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private static String studentJson(String carne) {
        return """
                {"carne": "%s", "name": "Estudiante %s", "email": "e%s@ejemplo.com"}
                """.formatted(carne, carne, carne);
    }

    private static String nextCarne() {
        return "2026%05d".formatted(SEQUENCE.incrementAndGet());
    }

    private static String nextCode() {
        return "CT-%d".formatted(SEQUENCE.incrementAndGet());
    }
}

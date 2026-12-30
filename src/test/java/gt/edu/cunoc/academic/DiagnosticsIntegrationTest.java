package gt.edu.cunoc.academic;

import static gt.edu.cunoc.academic.TestTokens.coordinator;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import gt.edu.cunoc.academic.identity.features.seedstaff.startup.StaffAccountsProperties;
import gt.edu.cunoc.academic.shared.web.RequestTracingFilter;
import gt.edu.cunoc.academic.students.application.exception.DuplicateCarneException;
import gt.edu.cunoc.academic.students.application.port.out.IStudentRepository;
import gt.edu.cunoc.academic.students.domain.Student;

/**
 * Lo que permite diagnosticar la API sin abrir el código: la salud, el identificador de cada petición y un log sin datos
 * sensibles. El formato JSON lo comprueba {@code JsonLogTest}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ExtendWith(OutputCaptureExtension.class)
class DiagnosticsIntegrationTest {

    @Autowired
    MockMvc mvc;
    @Autowired
    StaffAccountsProperties staff;
    @Autowired
    IStudentRepository students;

    @Nested
    class Health {

        @ParameterizedTest
        @ValueSource(strings = {"/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness"})
        void isPublicAndShowsNoInternalDetails(String path) throws Exception {
            mvc.perform(get(path))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("UP"))
                    .andExpect(jsonPath("$.components").doesNotExist())
                    .andExpect(jsonPath("$.details").doesNotExist());
        }

        @ParameterizedTest
        @ValueSource(strings = {"/actuator", "/actuator/env", "/actuator/metrics", "/actuator/loggers",
                "/actuator/configprops", "/actuator/beans", "/actuator/heapdump", "/actuator/health/db"})
        void nothingElseIsExposedEvenWithAToken(String path) throws Exception {
            mvc.perform(get(path).with(coordinator())).andExpect(status().isNotFound());
        }

        @Test
        void otherActuatorRoutesNeedATokenBeforeAnswering404() throws Exception {
            mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        }
    }

    @Nested
    class TraceId {

        @Test
        void anErrorCarriesTheSameIdInTheHeaderTheBodyAndTheLog(CapturedOutput output) throws Exception {
            var response = mvc.perform(get("/api/students/{id}/courses", 999_999).with(coordinator()))
                    .andExpect(status().isNotFound())
                    .andReturn().getResponse();

            String traceId = response.getHeader(RequestTracingFilter.HEADER);
            assertThat(traceId).matches("[0-9a-f]{32}");
            assertThat(JsonPath.<String>read(response.getContentAsString(), "$.traceId")).isEqualTo(traceId);
            assertThat(output).contains("[" + traceId + "]").contains("GET /api/students/999999/courses -> 404");
        }

        @Test
        void errorsFromTheSecurityChainAndFromValidationCarryItToo() throws Exception {
            mvc.perform(get("/api/students/1/courses").header(RequestTracingFilter.HEADER, "prueba-401"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(header().string(RequestTracingFilter.HEADER, "prueba-401"))
                    .andExpect(jsonPath("$.traceId").value("prueba-401"));
            mvc.perform(post("/api/students").with(coordinator()).header(RequestTracingFilter.HEADER, "prueba-400")
                            .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors").isNotEmpty())
                    .andExpect(jsonPath("$.traceId").value("prueba-400"));
        }
    }

    @Nested
    class SensitiveData {

        @Test
        void theLogHasNeitherThePasswordNorTheUserNorTheToken(CapturedOutput output) throws Exception {
            String body = login(staff.coordinator().password(), 200);
            String token = JsonPath.read(body, "$.accessToken");
            login("contraseña-equivocada", 401);
            mvc.perform(get("/api/students/999999/courses").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isNotFound());

            assertThat(output)
                    .contains("POST /api/auth/login -> 200", "POST /api/auth/login -> 401")
                    .doesNotContain(staff.coordinator().password(), staff.coordinator().username(),
                            "contraseña-equivocada", token);
        }

        /** El caso de dos registros simultáneos: la restricción de la base rechaza el segundo y Hibernate lo registra. */
        @Test
        void aRejectedRowIsLoggedWithTheConstraintButWithoutItsValues(CapturedOutput output) {
            Student student = Student.register("202799999", "Estudiante repetido", "repetido@ejemplo.com",
                    OffsetDateTime.now());
            students.save(student);

            assertThatThrownBy(() -> students.save(student)).isInstanceOf(DuplicateCarneException.class);

            assertThat(output).contains("uk_student_carne").doesNotContain("202799999", "repetido@ejemplo.com");
        }

        private String login(String password, int expected) throws Exception {
            return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\": \"%s\", \"password\": \"%s\"}"
                                    .formatted(staff.coordinator().username(), password)))
                    .andExpect(status().is(expected))
                    .andReturn().getResponse().getContentAsString();
        }
    }
}

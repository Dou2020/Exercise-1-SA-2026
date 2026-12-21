package gt.edu.cunoc.academic;

import static gt.edu.cunoc.academic.TestTokens.noAuthorities;
import static gt.edu.cunoc.academic.TestTokens.roleOnly;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import gt.edu.cunoc.academic.configuration.JwtProperties;
import gt.edu.cunoc.academic.identity.domain.Role;
import gt.edu.cunoc.academic.identity.features.seedstaff.startup.StaffAccountsProperties;

/**
 * Seguridad de punta a punta sobre PostgreSQL (Testcontainers): inicio de sesión real con las cuentas que se crean al
 * arrancar, JWT firmados de verdad y las reglas de acceso. Comprueba las tres respuestas que pide el enunciado (acceso
 * válido, 401 y 403), todas en Problem Details.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class SecurityIntegrationTest {

    private static final AtomicInteger SEQUENCE = new AtomicInteger();
    private static final MediaType PROBLEM = MediaType.APPLICATION_PROBLEM_JSON;
    private static final String BAD_CREDENTIALS = "Usuario o contraseña incorrectos";

    @Autowired
    MockMvc mvc;
    @Autowired
    StaffAccountsProperties staff;
    @Autowired
    JwtEncoder encoder;
    @Autowired
    JwtDecoder decoder;
    @Autowired
    JwtProperties jwt;

    @Nested
    class Login {

        @Test
        void issuesABearerTokenWithTheRoleAndItsPermissions() throws Exception {
            String body = login(staff.coordinator())
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.tokenType").value("Bearer"))
                    .andExpect(jsonPath("$.expiresIn").value(jwt.ttl().toSeconds()))
                    .andReturn().getResponse().getContentAsString();

            Jwt token = decoder.decode(JsonPath.read(body, "$.accessToken"));
            assertThat(token.getClaimAsString("iss")).isEqualTo(JwtProperties.ISSUER);
            assertThat(token.getSubject()).isEqualTo(staff.coordinator().username());
            assertThat(token.getClaimAsStringList("roles")).containsExactly("COORDINATOR");
            assertThat(token.getClaimAsStringList("permissions"))
                    .containsExactlyInAnyOrder("courses:write", "students:write", "enrollments:write");
            assertThat(Duration.between(token.getIssuedAt(), token.getExpiresAt())).isEqualTo(jwt.ttl());
        }

        @Test
        void theAssistantTokenHasNoCoursesWrite() throws Exception {
            Jwt token = decoder.decode(tokenOf(staff.assistant()));

            assertThat(token.getClaimAsStringList("roles")).containsExactly("ASSISTANT");
            assertThat(token.getClaimAsStringList("permissions"))
                    .containsExactlyInAnyOrder("students:write", "enrollments:write");
        }

        @Test
        void wrongPasswordIs401ProblemDetails() throws Exception {
            login(staff.coordinator().username(), "otra-contraseña")
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                    .andExpect(jsonPath("$.title").value("No autenticado"))
                    .andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.detail").value(BAD_CREDENTIALS))
                    .andExpect(jsonPath("$.instance").value("/api/auth/login"));
        }

        @Test
        void unknownUserGetsTheSameAnswerAsAWrongPassword() throws Exception {
            login("no.existe", staff.coordinator().password())
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.detail").value(BAD_CREDENTIALS));
        }

        @Test
        void blankFieldsAre400WithErrors() throws Exception {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\": \" \", \"password\": \"\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.errors[*].field", containsInAnyOrder("password", "username")));
        }
    }

    @Nested
    class ValidAccess {

        @Test
        void theCoordinatorTokenFromLoginRegistersACourse() throws Exception {
            String token = tokenOf(staff.coordinator());

            mvc.perform(post("/api/courses").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON).content(courseJson()))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.code").isString());
        }

        @Test
        void theAssistantRegistersStudentsAndReadsWithItsRole() throws Exception {
            String token = tokenOf(staff.assistant());

            String body = mvc.perform(post("/api/students").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON).content(studentJson()))
                    .andExpect(status().isCreated())
                    .andReturn().getResponse().getContentAsString();
            long id = ((Number) JsonPath.read(body, "$.id")).longValue();

            mvc.perform(get("/api/students/{id}/courses", id).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isOk());
        }

        @Test
        void documentationIsPublic() throws Exception {
            mvc.perform(get("/openapi.yaml")).andExpect(status().isOk());
            mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        }
    }

    @Nested
    class Unauthenticated {

        @Test
        void requestWithoutTokenIs401ProblemDetails() throws Exception {
            mvc.perform(get("/api/students/1/courses"))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer"))
                    .andExpect(jsonPath("$.title").value("No autenticado"))
                    .andExpect(jsonPath("$.status").value(401))
                    .andExpect(jsonPath("$.detail").value("Se requiere un token de acceso (Authorization: Bearer)"))
                    .andExpect(jsonPath("$.instance").value("/api/students/1/courses"));
        }

        @Test
        void writesWithoutTokenAre401Too() throws Exception {
            mvc.perform(post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(courseJson()))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentType(PROBLEM));
        }

        @Test
        void malformedTokenIs401() throws Exception {
            expectInvalidToken("abc.def.ghi");
        }

        @Test
        void tokenSignedWithAnotherKeyIs401() throws Exception {
            var otherKey = new SecretKeySpec(
                    "otra-clave-que-no-es-la-de-la-api-de-32-bytes".getBytes(StandardCharsets.UTF_8), "HmacSHA256");
            JwtEncoder forger = NimbusJwtEncoder.withSecretKey(otherKey).algorithm(MacAlgorithm.HS256).build();

            expectInvalidToken(sign(forger, JwtProperties.ISSUER, Instant.now(), Instant.now().plusSeconds(600)));
        }

        @Test
        void expiredTokenIs401() throws Exception {
            Instant issued = Instant.now().minus(Duration.ofHours(2));

            expectInvalidToken(sign(encoder, JwtProperties.ISSUER, issued, issued.plus(Duration.ofHours(1))));
        }

        @Test
        void tokenFromAnotherIssuerIs401() throws Exception {
            expectInvalidToken(sign(encoder, "otra-api", Instant.now(), Instant.now().plusSeconds(600)));
        }

        private void expectInvalidToken(String token) throws Exception {
            mvc.perform(get("/api/students/1/courses").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                    .andExpect(status().isUnauthorized())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, "Bearer error=\"invalid_token\""))
                    .andExpect(jsonPath("$.title").value("No autenticado"))
                    .andExpect(jsonPath("$.detail").value("El token de acceso no es válido o ya venció"));
        }
    }

    @Nested
    class Forbidden {

        @Test
        void theAssistantCannotRegisterCoursesWithoutCoursesWrite() throws Exception {
            String token = tokenOf(staff.assistant());

            mvc.perform(post("/api/courses").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON).content(courseJson()))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentType(PROBLEM))
                    .andExpect(jsonPath("$.title").value("Acceso denegado"))
                    .andExpect(jsonPath("$.status").value(403))
                    .andExpect(jsonPath("$.detail").value("No tiene permiso para realizar esta operación"))
                    .andExpect(jsonPath("$.instance").value("/api/courses"));
        }

        @Test
        void writesAreDecidedByPermissionNotByRole() throws Exception {
            // El mismo rol de asistente, pero sin sus permisos: la escritura se niega.
            mvc.perform(post("/api/students").with(roleOnly(Role.ASSISTANT))
                            .contentType(MediaType.APPLICATION_JSON).content(studentJson()))
                    .andExpect(status().isForbidden())
                    .andExpect(content().contentType(PROBLEM));
            // La consulta solo exige el rol: pasa la seguridad y llega al caso de uso (estudiante inexistente).
            mvc.perform(get("/api/students/{id}/courses", 999_999).with(roleOnly(Role.ASSISTANT)))
                    .andExpect(status().isNotFound());
        }

        @Test
        void readsNeedOneOfTheStaffRoles() throws Exception {
            mvc.perform(get("/api/students/1/courses").with(noAuthorities()))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.title").value("Acceso denegado"));
        }
    }

    // ---------------------------------------------------------------- utilidades

    private ResultActions login(StaffAccountsProperties.Account account) throws Exception {
        return login(account.username(), account.password());
    }

    private ResultActions login(String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\": \"%s\", \"password\": \"%s\"}".formatted(username, password)));
    }

    private String tokenOf(StaffAccountsProperties.Account account) throws Exception {
        String body = login(account).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private static String sign(JwtEncoder signer, String issuer, Instant issuedAt, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject("coordinador.prueba")
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .claim("roles", List.of("COORDINATOR"))
                .claim("permissions", List.of("courses:write", "students:write", "enrollments:write"))
                .build();
        return signer.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private static String studentJson() {
        String carne = "2027%05d".formatted(SEQUENCE.incrementAndGet());
        return """
                {"carne": "%s", "name": "Estudiante %s", "email": "s%s@ejemplo.com"}
                """.formatted(carne, carne, carne);
    }

    private static String courseJson() {
        return """
                {"code": "SEC-%d", "name": "Curso de seguridad", "capacity": 10}
                """.formatted(SEQUENCE.incrementAndGet());
    }
}

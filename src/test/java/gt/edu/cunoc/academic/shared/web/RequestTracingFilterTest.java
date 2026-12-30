package gt.edu.cunoc.academic.shared.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;

/** El identificador de correlación y la línea de log de cada petición, sin Spring. */
class RequestTracingFilterTest {

    private final RequestTracingFilter filter = new RequestTracingFilter();
    private final MockHttpServletResponse response = new MockHttpServletResponse();
    private final Logger logger = (Logger) LoggerFactory.getLogger(RequestTracingFilter.class);
    private final ListAppender<ILoggingEvent> lines = new ListAppender<>();

    @BeforeEach
    void captureLog() {
        logger.setLevel(Level.DEBUG);
        lines.start();
        logger.addAppender(lines);
    }

    @AfterEach
    void restoreLog() {
        logger.detachAppender(lines);
        logger.setLevel(null);
    }

    @Test
    void generatesAnIdAndUsesItInTheHeaderAndInTheLog() throws Exception {
        AtomicReference<String> duringTheRequest = new AtomicReference<>();

        filter.doFilter(get("/api/students/1/courses"), response,
                (req, res) -> duringTheRequest.set(MDC.get(RequestTracingFilter.MDC_KEY)));

        String traceId = response.getHeader(RequestTracingFilter.HEADER);
        assertThat(traceId).matches("[0-9a-f]{32}");
        assertThat(duringTheRequest).hasValue(traceId);
        assertThat(lines.list).singleElement().satisfies(line -> {
            assertThat(line.getLevel()).isEqualTo(Level.INFO);
            assertThat(line.getFormattedMessage()).matches("GET /api/students/1/courses -> 200 \\(\\d+ ms\\)");
            assertThat(line.getMDCPropertyMap()).containsEntry(RequestTracingFilter.MDC_KEY, traceId);
        });
    }

    @Test
    void keepsASafeIdSentByTheClient() throws Exception {
        MockHttpServletRequest request = get("/api/students/1/courses");
        request.addHeader(RequestTracingFilter.HEADER, "cliente-42");

        filter.doFilter(request, response, (req, res) -> { });

        assertThat(response.getHeader(RequestTracingFilter.HEADER)).isEqualTo("cliente-42");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "con espacio", "linea\r\nfalsa", "{\"level\":\"ERROR\"}",
            "12345678901234567890123456789012345678901234567890123456789012345"})
    void replacesAnUnsafeIdSentByTheClient(String unsafe) throws Exception {
        MockHttpServletRequest request = get("/api/students/1/courses");
        request.addHeader(RequestTracingFilter.HEADER, unsafe);

        filter.doFilter(request, response, (req, res) -> { });

        assertThat(response.getHeader(RequestTracingFilter.HEADER)).matches("[0-9a-f]{32}");
    }

    @Test
    void neverLogsTheQueryTheHeadersOrTheBody() throws Exception {
        MockHttpServletRequest request = get("/api/courses/IS-101/students");
        request.setQueryString("from=2026-12-01&carne=202612345");
        request.addHeader("Authorization", "Bearer token-secreto");
        request.setContent("{\"password\":\"clave-secreta\"}".getBytes());

        filter.doFilter(request, response, (req, res) -> { });

        assertThat(lines.list).singleElement().satisfies(line -> assertThat(line.getFormattedMessage())
                .startsWith("GET /api/courses/IS-101/students -> 200")
                .doesNotContain("from=", "202612345", "token-secreto", "clave-secreta"));
    }

    @Test
    void clearsTheIdAndStillLogsWhenTheRequestFails() {
        FilterChain broken = (req, res) -> {
            throw new ServletException("falla");
        };

        assertThatThrownBy(() -> filter.doFilter(get("/api/students"), response, broken))
                .isInstanceOf(ServletException.class);

        assertThat(MDC.get(RequestTracingFilter.MDC_KEY)).isNull();
        assertThat(lines.list).hasSize(1);
    }

    @Test
    void healthyProbesOnlyShowInDebugAndFailedOnesInInfo() throws Exception {
        filter.doFilter(get("/actuator/health/readiness"), response, (req, res) -> { });
        filter.doFilter(get("/actuator/health/readiness"), new MockHttpServletResponse(),
                (req, res) -> ((MockHttpServletResponse) res).setStatus(503));

        assertThat(lines.list).extracting(ILoggingEvent::getLevel).containsExactly(Level.DEBUG, Level.INFO);
    }

    private static MockHttpServletRequest get(String uri) {
        return new MockHttpServletRequest("GET", uri);
    }
}

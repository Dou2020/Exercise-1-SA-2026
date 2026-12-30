package gt.edu.cunoc.academic.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.boot.logging.logback.StructuredLogEncoder;
import org.springframework.core.env.Environment;
import org.springframework.core.env.StandardEnvironment;

import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.spi.LoggingEvent;

/**
 * El formato del log según el perfil. Lee los {@code application*.properties} reales y codifica una línea con el mismo
 * codificador que usa Spring Boot. No arranca la aplicación con el perfil {@code docker}: el sistema de log se configura
 * una sola vez por JVM, así que el resultado dependería de qué prueba corrió antes.
 */
class JsonLogTest {

    private static final String FORMAT = "logging.structured.format.console";

    @Test
    void theDockerProfileWritesOneJsonObjectPerLineWithTheTraceId() {
        String line = encode(environment("docker"), "GET /api/courses -> 401 (3 ms)\ncon salto de línea");

        assertThat(line).endsWith("\n");
        assertThat(line.strip()).doesNotContain("\n");
        DocumentContext json = JsonPath.parse(line);
        assertThat(json.<String>read("$.traceId")).isEqualTo("abc123");
        assertThat(json.<String>read("$.message")).isEqualTo("GET /api/courses -> 401 (3 ms)\ncon salto de línea");
        assertThat(json.<String>read("$.log.level")).isEqualTo("INFO");
        assertThat(json.<String>read("$.service.name")).isEqualTo("academic-api");
        assertThat(json.<String>read("$.@timestamp")).isNotBlank();
    }

    @Test
    void withoutTheProfileTheLogIsText() {
        Environment environment = environment();

        assertThat(environment.getProperty(FORMAT)).isNull();
        assertThat(environment.getProperty("logging.pattern.level")).contains("traceId");
    }

    private static Environment environment(String... profiles) {
        StandardEnvironment environment = new StandardEnvironment();
        ConfigDataEnvironmentPostProcessor.applyTo(environment, null, null, profiles);
        return environment;
    }

    private static String encode(Environment environment, String message) {
        LoggerContext context = new LoggerContext();
        context.putObject(Environment.class.getName(), environment);
        StructuredLogEncoder encoder = new StructuredLogEncoder();
        encoder.setContext(context);
        encoder.setFormat(environment.getRequiredProperty(FORMAT));
        encoder.setCharset(StandardCharsets.UTF_8);
        encoder.start();

        LoggingEvent event = new LoggingEvent("", context.getLogger("prueba"), Level.INFO, message, null, null);
        event.setMDCPropertyMap(Map.of("traceId", "abc123"));
        return new String(encoder.encode(event), StandardCharsets.UTF_8);
    }
}

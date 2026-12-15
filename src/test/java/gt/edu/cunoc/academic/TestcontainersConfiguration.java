package gt.edu.cunoc.academic;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * PostgreSQL real en un contenedor desechable, con la misma imagen que docker-compose.yml. {@code @ServiceConnection}
 * configura el datasource y Flyway aplica las migraciones al arrancar, igual que en ejecución normal. Las pruebas que
 * importan esta clase comparten el contexto de Spring y, por lo tanto, el contenedor.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer(DockerImageName.parse("postgres:16-alpine"));
    }
}

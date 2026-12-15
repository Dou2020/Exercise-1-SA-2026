package gt.edu.cunoc.academic;

import org.springframework.boot.SpringApplication;

/** {@code ./mvnw spring-boot:test-run}: arranca la API con PostgreSQL en Testcontainers, sin Docker Compose ni .env. */
public class TestAcademicApiApplication {

    public static void main(String[] args) {
        SpringApplication.from(AcademicApiApplication::main).with(TestcontainersConfiguration.class).run(args);
    }
}

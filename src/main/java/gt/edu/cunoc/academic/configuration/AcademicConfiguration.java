package gt.edu.cunoc.academic.configuration;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AcademicConfiguration {

    public static final ZoneId ZONE = ZoneId.of("America/Guatemala");

    /** Reloj inyectable: las pruebas pueden fijar la hora sin depender del sistema. */
    @Bean
    Clock clock() {
        return Clock.system(ZONE);
    }
}

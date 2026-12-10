package ec.coop.auth.common;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class ClockConfig {
    /** Reloj inyectable: los tests avanzan el tiempo para probar bloqueos y expiraciones. */
    @Bean
    Clock clock() {
        return Clock.system(ZoneId.of("America/Guayaquil"));
    }
}

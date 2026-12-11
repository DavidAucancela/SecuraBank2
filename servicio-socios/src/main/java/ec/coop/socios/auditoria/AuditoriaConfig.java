package ec.coop.socios.auditoria;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/** Auditoría de JPA: las columnas @CreatedBy y @LastModifiedBy se llenan con {@link AutorDeLaOperacion}. */
@Configuration
@EnableJpaAuditing(auditorAwareRef = "autorDeLaOperacion")
public class AuditoriaConfig {

    @Bean
    AuditorAware<String> autorDeLaOperacion() {
        return new AutorDeLaOperacion();
    }
}

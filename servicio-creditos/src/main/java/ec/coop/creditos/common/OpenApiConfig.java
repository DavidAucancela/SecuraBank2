package ec.coop.creditos.common;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Documentación OpenAPI en /v3/api-docs y Swagger UI en /swagger-ui.html.
 * El servidor relativo "/" hace que "Try it out" funcione igual directo o a través del gateway.
 */
@Configuration
public class OpenApiConfig {

    @Bean
    OpenAPI openApi() {
        return new OpenAPI()
                .info(new Info().title("Servicio de créditos").version("v1")
                        .description("Productos, solicitud, evaluación de reglas, amortización, desembolso y pagos (saga). Los errores siguen RFC 9457 (ProblemDetail)."))
                .servers(List.of(new Server().url("/")));
    }
}

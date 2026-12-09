package ec.coop.socios.common;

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
                .info(new Info().title("Servicio de socios y cuentas").version("v1")
                        .description("Socios, cuentas de ahorro y movimientos idempotentes por transaccionId. Los errores siguen RFC 9457 (ProblemDetail)."))
                .servers(List.of(new Server().url("/")));
    }
}

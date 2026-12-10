package ec.coop.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Pasado el máximo de intentos de ingreso por IP en la ventana, el gateway responde 429 sin llegar a servicio-auth. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "AUTH_URL=http://localhost:1", "LOGIN_MAXIMO_POR_MINUTO=3"
})
class LimiteLoginTest {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) { EmisorPrueba.registrar(r); }

    @LocalServerPort int puerto;

    @Test
    void elCuartoIntentoEnUnMinutoEsRechazadoCon429() {
        var cliente = WebTestClient.bindToServer().baseUrl("http://localhost:" + puerto).build();
        for (int i = 1; i <= 3; i++) {
            cliente.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON).bodyValue("{}").exchange()
                    .expectStatus().isEqualTo(503);
        }
        cliente.post().uri("/api/auth/login").contentType(MediaType.APPLICATION_JSON).bodyValue("{}").exchange()
                .expectStatus().isEqualTo(429)
                .expectHeader().exists(HttpHeaders.RETRY_AFTER)
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody().jsonPath("$.title").isEqualTo("Demasiados intentos");

        // Solo cuenta el ingreso: renovar no está limitado
        cliente.post().uri("/api/auth/refresh").exchange().expectStatus().isEqualTo(503);
    }
}

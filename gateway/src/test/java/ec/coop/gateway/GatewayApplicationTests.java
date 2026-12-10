package ec.coop.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Con los servicios apagados (puerto 1 no escucha), el gateway responde 503 en formato ProblemDetail. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "SOCIOS_URL=http://localhost:1",
        "CREDITOS_URL=http://localhost:1"
})
class GatewayApplicationTests {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) { EmisorPrueba.registrar(r); }

    @LocalServerPort int puerto;

    @Test
    void servicioCaidoDevuelve503ProblemDetail() {
        WebTestClient.bindToServer().baseUrl("http://localhost:" + puerto).build()
                .get().uri("/api/socios/1").headers(h -> h.setBearerAuth(EmisorPrueba.INSTANCIA.token("ASESOR"))).exchange()
                .expectStatus().isEqualTo(503)
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody()
                .jsonPath("$.title").isEqualTo("Servicio no disponible")
                .jsonPath("$.instance").isEqualTo("/api/socios/1");
    }
}

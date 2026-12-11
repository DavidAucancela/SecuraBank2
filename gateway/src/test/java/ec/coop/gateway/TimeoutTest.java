package ec.coop.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.net.InetSocketAddress;

/** Un servicio que no responde a tiempo produce 504 ProblemDetail en lugar de dejar la petición colgada. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TimeoutTest {

    static HttpServer lento;

    static {
        try {
            lento = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        lento.createContext("/", ex -> {
            try { Thread.sleep(3000); } catch (InterruptedException ignored) { }
            ex.sendResponseHeaders(200, -1);
            ex.close();
        });
        lento.start();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("SOCIOS_URL", () -> "http://localhost:" + lento.getAddress().getPort());
        r.add("GATEWAY_RESPONSE_TIMEOUT", () -> "500ms");
        EmisorPrueba.registrar(r);
    }

    @AfterAll
    static void detener() { lento.stop(0); }

    @LocalServerPort int puerto;

    @Test
    void servicioLentoDevuelve504() {
        WebTestClient.bindToServer().baseUrl("http://localhost:" + puerto).build()
                .get().uri("/api/socios/1").headers(h -> h.setBearerAuth(EmisorPrueba.INSTANCIA.token("ASESOR"))).exchange()
                .expectStatus().isEqualTo(504)
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody().jsonPath("$.title").isEqualTo("Tiempo agotado");
    }
}

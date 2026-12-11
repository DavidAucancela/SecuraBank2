package ec.coop.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Detrás de un proxy (Railway), la conexión es la del proxy. Con {@code gateway.saltos-proxy=1} el gateway toma la última
 * entrada de X-Forwarded-For (la que agregó el proxy) como IP del cliente y la deja sola, como última, hacia los servicios:
 * lo que el cliente escribió antes, y la dirección del proxy, no llegan a la bitácora.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "gateway.saltos-proxy=1")
class IpDetrasDeProxyTest {

    static final AtomicReference<String> recibida = new AtomicReference<>();
    static HttpServer servicio;

    static {
        try {
            servicio = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        servicio.createContext("/", ex -> {
            recibida.set(ex.getRequestHeaders().getFirst("X-Forwarded-For"));
            ex.sendResponseHeaders(204, -1);
            ex.close();
        });
        servicio.start();
    }

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("SOCIOS_URL", () -> "http://localhost:" + servicio.getAddress().getPort());
        EmisorPrueba.registrar(r);
    }

    @AfterAll
    static void detener() { servicio.stop(0); }

    @LocalServerPort int puerto;

    @Test
    void usaLaIpQueAgregoElProxyYDescartaLoDemas() {
        WebTestClient.bindToServer().baseUrl("http://localhost:" + puerto).build()
                .get().uri("/api/socios/1")
                .headers(h -> {
                    h.setBearerAuth(EmisorPrueba.INSTANCIA.token("ASESOR"));
                    h.add("X-Forwarded-For", "203.0.113.9, 198.51.100.7"); // lo primero lo escribió el cliente; lo último, el proxy
                })
                .exchange().expectStatus().isNoContent();

        assertEquals("198.51.100.7", recibida.get());
    }
}

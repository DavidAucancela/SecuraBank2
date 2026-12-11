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
 * Los servicios registran la IP del cliente (bitácora, sesiones abiertas) con la última entrada de
 * X-Forwarded-For: el gateway tiene que agregarla, y lo que envíe el cliente no puede quedar al final.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class CabecerasReenvioTest {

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
    void elGatewayAgregaLaIpDelClienteAlFinalDeXForwardedFor() {
        WebTestClient.bindToServer().baseUrl("http://localhost:" + puerto).build()
                .get().uri("/api/socios/1")
                .headers(h -> {
                    h.setBearerAuth(EmisorPrueba.INSTANCIA.token("ASESOR"));
                    h.add("X-Forwarded-For", "203.0.113.9"); // falsificada por el cliente
                })
                .exchange().expectStatus().isNoContent();

        String xff = recibida.get();
        assertNotNull(xff, "el gateway no envió X-Forwarded-For");
        String[] partes = xff.split(",");
        assertEquals("127.0.0.1", partes[partes.length - 1].trim());
    }
}

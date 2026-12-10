package ec.coop.gateway;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * El gateway exige un JWT válido en /api. Los servicios están apagados (puerto 1): un 503 significa
 * que la petición pasó la seguridad y se intentó reenviar.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "AUTH_URL=http://localhost:1", "SOCIOS_URL=http://localhost:1", "CREDITOS_URL=http://localhost:1"
})
class SeguridadGatewayTest {

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) { EmisorPrueba.registrar(r); }

    static final EmisorPrueba EMISOR = EmisorPrueba.INSTANCIA;

    @LocalServerPort int puerto;
    WebTestClient cliente;

    @BeforeEach
    void cliente() { cliente = WebTestClient.bindToServer().baseUrl("http://localhost:" + puerto).build(); }

    private WebTestClient.ResponseSpec get(String ruta, String token) {
        return cliente.get().uri(ruta).headers(h -> { if (token != null) h.setBearerAuth(token); }).exchange();
    }

    @Test
    void sinTokenResponde401ProblemDetail() {
        get("/api/socios/1", null)
                .expectStatus().isUnauthorized()
                .expectHeader().valueEquals(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .expectBody().jsonPath("$.title").isEqualTo("No autenticado");
    }

    @Test
    void conTokenValidoLlegaAlServicio() {
        get("/api/socios/1", EMISOR.token("ASESOR")).expectStatus().isEqualTo(503);
        get("/api/creditos", EMISOR.token("SISTEMA")).expectStatus().isEqualTo(503);
    }

    @Test
    void rechazaTokensVencidosFalsificadosODeOtroEmisorOAudiencia() {
        get("/api/socios/1", EMISOR.tokenVencido()).expectStatus().isUnauthorized();
        get("/api/socios/1", EMISOR.tokenFalsificado()).expectStatus().isUnauthorized();
        get("/api/socios/1", EMISOR.tokenConEmisor("http://otro-emisor")).expectStatus().isUnauthorized();
        get("/api/socios/1", EMISOR.tokenConAudiencia("otra-api")).expectStatus().isUnauthorized();
        get("/api/socios/1", "no-es-un-jwt").expectStatus().isUnauthorized();
    }

    @Test
    void ingresarRenovarYSalirNoExigenToken() {
        for (String ruta : new String[]{"/api/auth/login", "/api/auth/refresh", "/api/auth/logout"}) {
            cliente.post().uri(ruta).contentType(MediaType.APPLICATION_JSON).bodyValue("{}").exchange()
                    .expectStatus().isEqualTo(503);
        }
        // El resto de servicio-auth sí lo exige
        get("/api/usuarios", null).expectStatus().isUnauthorized();
        get("/api/auth/yo", null).expectStatus().isUnauthorized();
    }

    @Test
    void lasRutasDelActuatorSonSoloParaAdmin() {
        get("/actuator/health", null).expectStatus().isOk();
        get("/actuator/gateway/routes", null).expectStatus().isUnauthorized();
        get("/actuator/gateway/routes", EMISOR.token("ASESOR")).expectStatus().isForbidden();
        get("/actuator", EMISOR.token("ADMIN")).expectStatus().isOk();
    }

    @Test
    void laDocumentacionSoloExponeLaEspecificacion() {
        get("/docs/socios/v3/api-docs", null).expectStatus().isEqualTo(503);
        // Antes /docs/socios/** reenviaba cualquier ruta del servicio, saltando las reglas de /api
        get("/docs/socios/api/socios", null).expectStatus().isUnauthorized();
        get("/docs/socios/api/socios", EMISOR.token("ADMIN")).expectStatus().isForbidden();
    }
}

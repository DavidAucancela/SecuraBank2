package ec.coop.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class FallbackSpaTest {

    @Test
    void lasPaginasDeLaSpaRecibenIndexHtml() {
        assertTrue(FallbackSpa.esPagina(HttpMethod.GET, "/"));
        assertTrue(FallbackSpa.esPagina(HttpMethod.GET, "/socios/3"));
        assertTrue(FallbackSpa.esPagina(HttpMethod.GET, "/creditos/nuevo"));
        assertTrue(FallbackSpa.esPagina(HttpMethod.GET, "/ingresar"));
    }

    @Test
    void laApiLosArchivosYLosDemasMetodosNoSeTocan() {
        assertFalse(FallbackSpa.esPagina(HttpMethod.GET, "/api/socios"));
        assertFalse(FallbackSpa.esPagina(HttpMethod.GET, "/api/auth/invitado"));
        assertFalse(FallbackSpa.esPagina(HttpMethod.GET, "/docs/socios/v3/api-docs"));
        assertFalse(FallbackSpa.esPagina(HttpMethod.GET, "/actuator/health"));
        assertFalse(FallbackSpa.esPagina(HttpMethod.GET, "/swagger-ui/index.html"));
        assertFalse(FallbackSpa.esPagina(HttpMethod.GET, "/main-4F2A.js"));
        assertFalse(FallbackSpa.esPagina(HttpMethod.GET, "/favicon.ico"));
        assertFalse(FallbackSpa.esPagina(HttpMethod.POST, "/socios/3"));
    }

    @Test
    void reescribeLaRutaYMarcaIndexSinCache() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/socios/3").build());
        var vista = new AtomicReference<String>();
        new FallbackSpa().filter(exchange, e -> {
            vista.set(e.getRequest().getPath().value());
            return reactor.core.publisher.Mono.empty();
        }).block();
        assertEquals("/index.html", vista.get());
        assertEquals("no-cache", exchange.getResponse().getHeaders().getFirst(HttpHeaders.CACHE_CONTROL));
    }
}

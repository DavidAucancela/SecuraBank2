package ec.coop.gateway;

import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Sirve el frontend (Angular) desde el propio gateway cuando está empaquetado en {@code static/} (imagen de despliegue):
 * una dirección de página como {@code /socios/3}, que no es un archivo ni parte de la API, recibe {@code index.html} y el
 * enrutador del navegador hace el resto. Sin frontend empaquetado (desarrollo) responde 404 como cualquier ruta desconocida.
 */
@Component
@Order(0)
public class FallbackSpa implements WebFilter {

    /** Rutas que el gateway atiende por sí mismo y nunca son páginas. */
    private static final List<String> NO_PAGINA = List.of("/api/", "/docs/", "/actuator", "/swagger-ui", "/v3/", "/webjars/");

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String ruta = exchange.getRequest().getPath().value();
        if (esPagina(exchange.getRequest().getMethod(), ruta)) {
            exchange = exchange.mutate().request(r -> r.path("/index.html")).build();
        }
        if (ruta.equals("/") || ruta.equals("/index.html") || exchange.getRequest().getPath().value().equals("/index.html")) {
            // index.html referencia archivos con huella: debe revalidarse siempre para ver las versiones nuevas
            exchange.getResponse().getHeaders().set(HttpHeaders.CACHE_CONTROL, "no-cache");
        }
        return chain.filter(exchange);
    }

    static boolean esPagina(HttpMethod metodo, String ruta) {
        if (!HttpMethod.GET.equals(metodo)) return false;
        if (ruta.equals("/index.html")) return false;
        if (NO_PAGINA.stream().anyMatch(ruta::startsWith)) return false;
        String ultimo = ruta.substring(ruta.lastIndexOf('/') + 1);
        return !ultimo.contains(".");   // main-XXXX.js, favicon.ico, etc. son archivos
    }
}

package ec.coop.gateway;

import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;

import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeoutException;

/**
 * Cuando un servicio no responde, el frontend recibe el mismo formato ProblemDetail (RFC 9457)
 * que devuelven los servicios: 503 si no se pudo conectar, 504 si se agotó el tiempo.
 * Los demás errores siguen al manejador por defecto.
 */
@Component
@Order(-2) // antes que DefaultErrorWebExceptionHandler (-1)
public class ErrorServicioHandler implements WebExceptionHandler {

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        HttpStatus status = clasificar(ex);
        if (status == null || exchange.getResponse().isCommitted()) return Mono.error(ex);

        String detalle = status == HttpStatus.SERVICE_UNAVAILABLE
                ? "El servicio no está disponible; intente en unos segundos"
                : "El servicio tardó demasiado en responder; el resultado es incierto, reintente con el mismo transaccionId";
        String json = """
                {"type":"about:blank","title":"%s","status":%d,"detail":"%s","instance":"%s"}"""
                .formatted(status == HttpStatus.SERVICE_UNAVAILABLE ? "Servicio no disponible" : "Tiempo agotado",
                        status.value(), detalle, exchange.getRequest().getPath().value().replace("\"", ""));

        var response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        DataBuffer buffer = response.bufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    static HttpStatus clasificar(Throwable ex) {
        for (Throwable t = ex; t != null; t = t.getCause()) {
            // ConnectException: puerto cerrado; NoRouteToHost: contenedor detenido; UnknownHost: DNS sin el servicio
            if (t instanceof ConnectException || t instanceof NoRouteToHostException || t instanceof UnknownHostException) {
                return HttpStatus.SERVICE_UNAVAILABLE;
            }
            if (t instanceof TimeoutException) return HttpStatus.GATEWAY_TIMEOUT;
            // El gateway convierte el response-timeout en ResponseStatusException(504) sin la causa original
            if (t instanceof ResponseStatusException rse && rse.getStatusCode().value() == 504) {
                return HttpStatus.GATEWAY_TIMEOUT;
            }
            if (t.getCause() == t) break;
        }
        return null;
    }
}

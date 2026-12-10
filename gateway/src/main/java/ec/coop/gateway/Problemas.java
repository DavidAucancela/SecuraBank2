package ec.coop.gateway;

import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

/** Respuestas de error del propio gateway en formato ProblemDetail (RFC 9457). */
final class Problemas {

    private Problemas() {}

    /** titulo y detalle son textos fijos del gateway (no se escapan). */
    static Mono<Void> escribir(ServerWebExchange exchange, HttpStatus status, String titulo, String detalle,
                               Consumer<HttpHeaders> cabeceras) {
        var response = exchange.getResponse();
        if (response.isCommitted()) return Mono.empty();
        String json = """
                {"type":"about:blank","title":"%s","status":%d,"detail":"%s","instance":"%s"}"""
                .formatted(titulo, status.value(), detalle, exchange.getRequest().getPath().value().replace("\"", ""));
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        cabeceras.accept(response.getHeaders());
        DataBuffer buffer = response.bufferFactory().wrap(json.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }
}

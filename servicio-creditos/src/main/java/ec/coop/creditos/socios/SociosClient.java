package ec.coop.creditos.socios;

import ec.coop.creditos.common.ConflictoException;
import ec.coop.creditos.common.RecursoNoEncontradoException;
import ec.coop.creditos.common.ReglaNegocioException;
import ec.coop.creditos.common.ServicioNoDisponibleException;
import ec.coop.creditos.seguridad.Actor;
import ec.coop.creditos.seguridad.TokenSistema;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.function.Supplier;

/**
 * Cliente HTTP del servicio de socios y cuentas (llamada directa, sin pasar por el gateway).
 * Traduce las respuestas remotas a excepciones locales:
 * 404 → no encontrado, 409 → conflicto, 422 → regla de negocio,
 * 5xx o timeout → servicio no disponible (resultado incierto: se puede reintentar con el mismo transaccionId).
 * Cada llamada lleva un token de sistema (rol SISTEMA): solo con él socios acepta desembolsos, pagos y reversos.
 */
@Component
public class SociosClient {

    public record SocioDto(Long id, String cedula, String estado, LocalDate fechaIngreso, BigDecimal ingresosMensuales) {}

    public record CuentaDto(Long id, String numeroCuenta, Long socioId, BigDecimal saldo, String estado) {}

    public record MovimientoDto(Long id, String tipo, BigDecimal monto, BigDecimal saldoResultante, String transaccionId) {}

    record OperacionBody(String transaccionId, BigDecimal monto, String tipo, String descripcion) {}

    record ReversoBody(String transaccionId, String transaccionOriginalId, String motivo) {}

    private final RestClient http;

    public SociosClient(@Value("${servicios.socios-url}") String baseUrl,
                        @Value("${servicios.timeout-ms:3000}") long timeoutMs,
                        TokenSistema tokenSistema) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(timeoutMs));
        factory.setReadTimeout(Duration.ofMillis(timeoutMs));
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(factory)
                .requestInterceptor(tokenSistema)
                .requestInterceptor(SociosClient::conActor).build();
    }

    public SocioDto obtenerSocio(Long socioId) {
        return llamar(() -> http.get().uri("/api/socios/{id}", socioId).retrieve().body(SocioDto.class));
    }

    public CuentaDto obtenerCuenta(Long cuentaId) {
        return llamar(() -> http.get().uri("/api/cuentas/{id}", cuentaId).retrieve().body(CuentaDto.class));
    }

    /** Acredita el desembolso. Idempotente por transaccionId. */
    public MovimientoDto acreditarDesembolso(Long cuentaId, String transaccionId, BigDecimal monto, String descripcion) {
        return post("/api/cuentas/{id}/depositos", cuentaId,
                new OperacionBody(transaccionId, monto, "DESEMBOLSO_CREDITO", descripcion));
    }

    /** Debita una cuota. Idempotente por transaccionId. */
    public MovimientoDto debitarPago(Long cuentaId, String transaccionId, BigDecimal monto, String descripcion) {
        return post("/api/cuentas/{id}/retiros", cuentaId,
                new OperacionBody(transaccionId, monto, "PAGO_CREDITO", descripcion));
    }

    /** Compensación: anula un movimiento anterior. */
    public MovimientoDto reversar(Long cuentaId, String transaccionId, String transaccionOriginalId, String motivo) {
        return post("/api/cuentas/{id}/reversos", cuentaId,
                new ReversoBody(transaccionId, transaccionOriginalId, motivo));
    }

    /**
     * Con el token de sistema, socios solo ve «servicio-creditos». Esta cabecera dice a nombre de quién se hace
     * la operación; socios la acepta únicamente de un token con rol SISTEMA.
     */
    static ClientHttpResponse conActor(HttpRequest req, byte[] cuerpo, ClientHttpRequestExecution ejecucion) throws IOException {
        Actor.actual().ifPresent(a -> req.getHeaders().set(CABECERA_ACTOR, a));
        return ejecucion.execute(req, cuerpo);
    }

    public static final String CABECERA_ACTOR = "X-Actor";

    private MovimientoDto post(String uri, Long cuentaId, Object body) {
        return llamar(() -> http.post().uri(uri, cuentaId).contentType(MediaType.APPLICATION_JSON)
                .body(body).retrieve().body(MovimientoDto.class));
    }

    private <T> T llamar(Supplier<T> llamada) {
        try {
            return llamada.get();
        } catch (HttpClientErrorException e) {
            String detalle = detalle(e);
            HttpStatus status = HttpStatus.resolve(e.getStatusCode().value());
            if (status == HttpStatus.NOT_FOUND) throw new RecursoNoEncontradoException(detalle);
            if (status == HttpStatus.CONFLICT) throw new ConflictoException(detalle);
            if (status == HttpStatus.UNPROCESSABLE_CONTENT) throw new ReglaNegocioException(detalle);
            throw new ServicioNoDisponibleException("Respuesta inesperada del servicio de socios: " + e.getStatusCode(), e);
        } catch (RestClientException e) {
            // 5xx, timeout o conexión rechazada: no sabemos si la operación se aplicó
            throw new ServicioNoDisponibleException("El servicio de socios no responde", e);
        }
    }

    private static String detalle(HttpClientErrorException e) {
        try {
            ProblemDetail pd = e.getResponseBodyAs(ProblemDetail.class);
            if (pd != null && pd.getDetail() != null) return pd.getDetail();
        } catch (RuntimeException ignorada) {
            // cuerpo no es ProblemDetail
        }
        return "Servicio de socios respondió " + e.getStatusCode();
    }
}

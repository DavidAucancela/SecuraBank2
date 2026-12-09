package ec.coop.creditos.socios;

import ec.coop.creditos.common.RecursoNoEncontradoException;
import ec.coop.creditos.common.ServicioNoDisponibleException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;

/** Cliente HTTP del servicio de socios y cuentas. Llama directo al servicio, sin pasar por el gateway. */
@Component
public class SociosClient {

    public record SocioDto(Long id, String cedula, String estado, LocalDate fechaIngreso, BigDecimal ingresosMensuales) {}

    public record CuentaDto(Long id, String numeroCuenta, Long socioId, BigDecimal saldo, String estado) {}

    private final RestClient http;

    public SociosClient(@Value("${servicios.socios-url}") String baseUrl,
                        @Value("${servicios.timeout-ms:3000}") long timeoutMs) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(timeoutMs));
        factory.setReadTimeout(Duration.ofMillis(timeoutMs));
        this.http = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    public SocioDto obtenerSocio(Long socioId) {
        return get("/api/socios/{id}", SocioDto.class, socioId, "Socio " + socioId + " no existe");
    }

    public CuentaDto obtenerCuenta(Long cuentaId) {
        return get("/api/cuentas/{id}", CuentaDto.class, cuentaId, "Cuenta " + cuentaId + " no existe");
    }

    private <T> T get(String uri, Class<T> tipo, Object id, String mensaje404) {
        try {
            return http.get().uri(uri, id).retrieve().body(tipo);
        } catch (HttpClientErrorException e) {
            if (e.getStatusCode() == HttpStatus.NOT_FOUND) throw new RecursoNoEncontradoException(mensaje404);
            throw new ServicioNoDisponibleException("Respuesta inesperada del servicio de socios: " + e.getStatusCode(), e);
        } catch (ResourceAccessException e) {
            throw new ServicioNoDisponibleException("El servicio de socios no responde", e);
        } catch (RestClientException e) {
            throw new ServicioNoDisponibleException("Error al consultar el servicio de socios", e);
        }
    }
}

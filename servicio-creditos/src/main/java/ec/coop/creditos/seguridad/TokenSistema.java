package ec.coop.creditos.seguridad;

import ec.coop.creditos.common.ServicioNoDisponibleException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpRequest;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;

/**
 * Agrega un token de sistema (rol SISTEMA) a las llamadas a otros servicios. Lo pide a servicio-auth con
 * client credentials y lo reutiliza hasta 30 s antes de que venza. Si el servicio llamado responde 401
 * (p. ej. servicio-auth reinició con otra clave), pide uno nuevo y reintenta una vez: la petición no se
 * procesó, y además los movimientos son idempotentes por transaccionId.
 */
@Slf4j
@Component
public class TokenSistema implements ClientHttpRequestInterceptor {

    private static final Duration MARGEN = Duration.ofSeconds(30);

    private record Token(String valor, Instant expira) {}

    private final RestClient http;
    private final String tokenUri;
    private final String clienteId;
    private final String secreto;
    private final Clock clock;
    private volatile Token actual;

    @Autowired
    public TokenSistema(@Value("${servicios.auth.token-uri}") String tokenUri,
                        @Value("${servicios.auth.cliente-id}") String clienteId,
                        @Value("${servicios.auth.secreto}") String secreto,
                        @Value("${servicios.timeout-ms:3000}") long timeoutMs,
                        Clock clock) {
        this(RestClient.builder().requestFactory(fabrica(timeoutMs)), tokenUri, clienteId, secreto, clock);
        if (!StringUtils.hasText(secreto)) {
            log.warn("CREDITOS_CLIENT_SECRET no está definido: las llamadas al servicio de socios fallarán");
        }
    }

    TokenSistema(RestClient.Builder builder, String tokenUri, String clienteId, String secreto, Clock clock) {
        this.http = builder.build();
        this.tokenUri = tokenUri;
        this.clienteId = clienteId;
        this.secreto = secreto;
        this.clock = clock;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest req, byte[] body, ClientHttpRequestExecution ejecucion) throws IOException {
        req.getHeaders().setBearerAuth(vigente());
        ClientHttpResponse res = ejecucion.execute(req, body);
        if (res.getStatusCode().value() != 401) return res;
        res.close();
        invalidar();
        req.getHeaders().setBearerAuth(vigente());
        return ejecucion.execute(req, body);
    }

    String vigente() {
        Token t = actual;
        if (t != null && t.expira().minus(MARGEN).isAfter(clock.instant())) return t.valor();
        synchronized (this) {
            t = actual;
            if (t == null || !t.expira().minus(MARGEN).isAfter(clock.instant())) {
                t = solicitar();
                actual = t;
            }
            return t.valor();
        }
    }

    void invalidar() { actual = null; }

    private Token solicitar() {
        try {
            Map<?, ?> r = http.post().uri(tokenUri)
                    .headers(h -> h.setBasicAuth(clienteId, secreto == null ? "" : secreto))
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body("grant_type=client_credentials")
                    .retrieve().body(Map.class);
            if (r == null || !(r.get("access_token") instanceof String valor) || !(r.get("expires_in") instanceof Number segundos)) {
                throw new ServicioNoDisponibleException("Respuesta inválida del servicio de autenticación", null);
            }
            return new Token(valor, clock.instant().plusSeconds(segundos.longValue()));
        } catch (RestClientException e) {
            throw new ServicioNoDisponibleException("No se pudo obtener el token de sistema del servicio de autenticación", e);
        }
    }

    private static SimpleClientHttpRequestFactory fabrica(long timeoutMs) {
        var f = new SimpleClientHttpRequestFactory();
        f.setConnectTimeout(Duration.ofMillis(timeoutMs));
        f.setReadTimeout(Duration.ofMillis(timeoutMs));
        return f;
    }
}

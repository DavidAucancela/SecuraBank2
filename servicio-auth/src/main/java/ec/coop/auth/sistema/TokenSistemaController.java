package ec.coop.auth.sistema;

import ec.coop.auth.acceso.RegistroAccesos;
import ec.coop.auth.acceso.TipoEvento;
import ec.coop.auth.common.ClienteHttp;
import ec.coop.auth.config.AuthProperties;
import ec.coop.auth.sesion.EmisorTokens;
import ec.coop.auth.sesion.TokenEmitido;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;

/**
 * Tokens para llamadas entre servicios (OAuth 2.0 client credentials, RFC 6749 §4.4), con el rol SISTEMA.
 * El cliente se autentica con HTTP Basic. Solo en la red interna: el gateway no lo enruta.
 */
@RestController
@RequiredArgsConstructor
public class TokenSistemaController {

    private final AuthProperties props;
    private final EmisorTokens emisor;
    private final RegistroAccesos accesos;
    private final Clock clock;

    @PostMapping(value = "/oauth2/token", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    @Transactional
    public ResponseEntity<Map<String, Object>> token(@RequestParam("grant_type") String tipo, HttpServletRequest http) {
        if (!"client_credentials".equals(tipo)) {
            return ResponseEntity.badRequest().body(Map.of("error", "unsupported_grant_type"));
        }
        Optional<String[]> credenciales = basic(http.getHeader(HttpHeaders.AUTHORIZATION));
        Optional<AuthProperties.Cliente> cliente = credenciales.flatMap(c -> autenticar(c[0], c[1]));
        if (cliente.isEmpty()) {
            accesos.registrar(TipoEvento.CLIENTE_RECHAZADO, credenciales.map(c -> c[0]).orElse(null), null,
                    ClienteHttp.de(http).ip(), "Credenciales de cliente inválidas");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .header(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"securabank\"")
                    .body(Map.of("error", "invalid_client"));
        }
        TokenEmitido t = emisor.sistema(cliente.get().id(), cliente.get().roles());
        long segundos = Duration.between(clock.instant(), t.expira()).toSeconds();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Map.of("access_token", t.valor(), "token_type", "Bearer", "expires_in", segundos));
    }

    private Optional<AuthProperties.Cliente> autenticar(String id, String secreto) {
        return props.clientes().stream()
                .filter(c -> StringUtils.hasText(c.secreto()) && c.id().equals(id))
                .filter(c -> iguales(c.secreto(), secreto))
                .findFirst();
    }

    /** Comparación en tiempo constante (sobre los resúmenes, para no depender de la longitud). */
    private static boolean iguales(String esperado, String recibido) {
        try {
            var sha = MessageDigest.getInstance("SHA-256");
            byte[] a = sha.digest(esperado.getBytes(StandardCharsets.UTF_8));
            byte[] b = sha.digest(recibido.getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(a, b);
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Optional<String[]> basic(String cabecera) {
        if (cabecera == null || !cabecera.regionMatches(true, 0, "Basic ", 0, 6)) return Optional.empty();
        try {
            String decodificado = new String(Base64.getDecoder().decode(cabecera.substring(6).trim()), StandardCharsets.UTF_8);
            int i = decodificado.indexOf(':');
            return i < 1 ? Optional.empty() : Optional.of(new String[]{decodificado.substring(0, i), decodificado.substring(i + 1)});
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}

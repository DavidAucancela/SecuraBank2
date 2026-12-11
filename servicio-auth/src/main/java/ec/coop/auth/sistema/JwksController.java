package ec.coop.auth.sistema;

import ec.coop.auth.config.ClavesJwt;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Map;

/** Claves públicas para validar tokens (RFC 7517). Solo en la red interna: el gateway no lo enruta. */
@RestController
@RequiredArgsConstructor
public class JwksController {

    private final ClavesJwt claves;

    @GetMapping("/.well-known/jwks.json")
    public ResponseEntity<Map<String, Object>> jwks() {
        return ResponseEntity.ok().cacheControl(CacheControl.maxAge(Duration.ofMinutes(5))).body(claves.jwks());
    }
}

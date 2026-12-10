package ec.coop.gateway;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.springframework.test.context.DynamicPropertyRegistry;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.UUID;

/**
 * Hace de servicio-auth en los tests: publica un JWKS por HTTP y firma tokens. Así se prueba la
 * configuración real del gateway (descarga de claves, firma, emisor, audiencia, vigencia).
 */
public final class EmisorPrueba {

    public static final String EMISOR = "http://servicio-auth:8083";
    public static final String AUDIENCIA = "securabank-api";
    public static final EmisorPrueba INSTANCIA = new EmisorPrueba();

    private final RSAKey clave;
    private final RSAKey otraClave;
    private final HttpServer servidor;

    private EmisorPrueba() {
        try {
            clave = new RSAKeyGenerator(2048).keyID("prueba").generate();
            otraClave = new RSAKeyGenerator(2048).keyID("prueba").generate();
            servidor = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        } catch (JOSEException | IOException e) {
            throw new IllegalStateException(e);
        }
        byte[] jwks = new JWKSet(clave.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
        servidor.createContext("/jwks.json", ex -> {
            ex.getResponseHeaders().set("Content-Type", "application/json");
            ex.sendResponseHeaders(200, jwks.length);
            ex.getResponseBody().write(jwks);
            ex.close();
        });
        servidor.start();
    }

    /** Para @DynamicPropertySource: apunta el gateway a este JWKS. */
    public static void registrar(DynamicPropertyRegistry r) {
        r.add("AUTH_JWKS_URI", () -> "http://localhost:" + INSTANCIA.servidor.getAddress().getPort() + "/jwks.json");
        r.add("AUTH_EMISOR", () -> EMISOR);
    }

    public String token(String... roles) {
        return firmar(clave, List.of(roles), AUDIENCIA, EMISOR, Duration.ofMinutes(5));
    }

    public String tokenConAudiencia(String audiencia) {
        return firmar(clave, List.of("ASESOR"), audiencia, EMISOR, Duration.ofMinutes(5));
    }

    public String tokenConEmisor(String emisor) {
        return firmar(clave, List.of("ASESOR"), AUDIENCIA, emisor, Duration.ofMinutes(5));
    }

    public String tokenVencido() {
        return firmar(clave, List.of("ASESOR"), AUDIENCIA, EMISOR, Duration.ofMinutes(-5));
    }

    /** Mismo kid pero otra clave: la firma no coincide con la publicada. */
    public String tokenFalsificado() {
        return firmar(otraClave, List.of("ADMIN"), AUDIENCIA, EMISOR, Duration.ofMinutes(5));
    }

    private static String firmar(RSAKey clave, List<String> roles, String audiencia, String emisor, Duration vigencia) {
        Instant ahora = Instant.now();
        var claims = new JWTClaimsSet.Builder()
                .issuer(emisor).audience(audiencia).subject("prueba").jwtID(UUID.randomUUID().toString())
                .issueTime(Date.from(ahora.minusSeconds(600))).expirationTime(Date.from(ahora.plus(vigencia)))
                .claim("roles", roles).build();
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(clave.getKeyID()).type(JOSEObjectType.JWT).build(), claims);
        try {
            jwt.sign(new RSASSASigner(clave));
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
        return jwt.serialize();
    }
}

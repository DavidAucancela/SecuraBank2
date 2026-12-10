package ec.coop.auth.sesion;

import ec.coop.auth.config.AuthProperties;
import ec.coop.auth.config.ClavesJwt;
import ec.coop.auth.usuario.Usuario;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Firma los tokens de acceso (JWT RS256). Son de vida corta y no se guardan: los servicios los validan
 * con la clave pública. Con contraseña temporal el token no lleva roles y solo sirve para cambiarla.
 */
@Component
@RequiredArgsConstructor
public class EmisorTokens {

    private final JwtEncoder encoder;
    private final ClavesJwt claves;
    private final AuthProperties props;
    private final Clock clock;

    /** @param sesion familia del token de renovación (claim {@code sid}): identifica "esta sesión" ante el usuario. */
    public TokenEmitido acceso(Usuario u, String sesion) {
        List<String> roles = u.isDebeCambiarContrasena() ? List.of()
                : u.getRoles().stream().map(Enum::name).sorted().toList();
        var claims = base(u.getUsuario(), props.accesoTtl())
                .claim("uid", u.getId())
                .claim("sid", sesion)
                .claim("nombre", u.getNombre())
                .claim("roles", roles);
        if (u.isDebeCambiarContrasena()) claims.claim("cambio_pendiente", true);
        return firmar(claims.build());
    }

    public TokenEmitido sistema(String clienteId, List<String> roles) {
        return firmar(base(clienteId, props.sistemaTtl()).claim("roles", roles).build());
    }

    private JwtClaimsSet.Builder base(String sujeto, Duration vigencia) {
        Instant ahora = clock.instant();
        return JwtClaimsSet.builder()
                .issuer(props.emisor())
                .audience(List.of(props.audiencia()))
                .subject(sujeto)
                .issuedAt(ahora)
                .expiresAt(ahora.plus(vigencia))
                .id(UUID.randomUUID().toString());
    }

    private TokenEmitido firmar(JwtClaimsSet claims) {
        var cabecera = JwsHeader.with(SignatureAlgorithm.RS256).keyId(claves.kid()).type("JWT").build();
        String valor = encoder.encode(JwtEncoderParameters.from(cabecera, claims)).getTokenValue();
        return new TokenEmitido(valor, claims.getExpiresAt());
    }
}

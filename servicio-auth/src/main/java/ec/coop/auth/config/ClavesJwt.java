package ec.coop.auth.config;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateCrtKey;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.util.Base64;
import java.util.Map;

/**
 * Clave RSA con la que se firman los tokens (RS256). Los servicios solo conocen la pública, vía JWKS,
 * identificada por su {@code kid} (huella RFC 7638): así se podrá rotar publicando dos claves a la vez.
 */
@Slf4j
@Component
public class ClavesJwt {

    private final RSAKey clave;

    public ClavesJwt(AuthProperties props) {
        try {
            RSAPrivateCrtKey privada;
            RSAPublicKey publica;
            if (StringUtils.hasText(props.clavePrivada())) {
                privada = leerPem(props.clavePrivada());
                publica = (RSAPublicKey) KeyFactory.getInstance("RSA")
                        .generatePublic(new RSAPublicKeySpec(privada.getModulus(), privada.getPublicExponent()));
            } else {
                var generador = KeyPairGenerator.getInstance("RSA");
                generador.initialize(2048);
                var par = generador.generateKeyPair();
                privada = (RSAPrivateCrtKey) par.getPrivate();
                publica = (RSAPublicKey) par.getPublic();
                log.warn("AUTH_CLAVE_PRIVADA no está definida: se generó una clave temporal. "
                        + "Los tokens de acceso dejarán de valer al reiniciar; en producción configure una clave fija.");
            }
            this.clave = new RSAKey.Builder(publica).privateKey((RSAPrivateKey) privada)
                    .keyUse(KeyUse.SIGNATURE).algorithm(JWSAlgorithm.RS256)
                    .keyIDFromThumbprint().build();
        } catch (GeneralSecurityException | JOSEException | IllegalArgumentException e) {
            throw new IllegalStateException("No se pudo cargar la clave de firma de tokens", e);
        }
    }

    public RSAKey clave() { return clave; }

    public RSAPublicKey publica() {
        try {
            return clave.toRSAPublicKey();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    public String kid() { return clave.getKeyID(); }

    /** Documento JWKS con la parte pública. */
    public Map<String, Object> jwks() { return new JWKSet(clave.toPublicJWK()).toJSONObject(); }

    private static RSAPrivateCrtKey leerPem(String pem) throws GeneralSecurityException {
        String base64 = pem.replaceAll("-----(BEGIN|END) PRIVATE KEY-----", "").replaceAll("\\s", "");
        return (RSAPrivateCrtKey) KeyFactory.getInstance("RSA")
                .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(base64)));
    }
}

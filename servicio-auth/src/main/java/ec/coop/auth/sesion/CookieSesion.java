package ec.coop.auth.sesion;

import ec.coop.auth.config.AuthProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;
import org.springframework.web.util.WebUtils;

import java.time.Clock;
import java.time.Duration;

/**
 * Cookie del token de renovación: httpOnly (JavaScript no la lee), Secure, SameSite=Strict
 * (no viaja en peticiones iniciadas desde otro sitio) y limitada a /api/auth.
 */
@Component
@RequiredArgsConstructor
public class CookieSesion {

    private final AuthProperties props;
    private final Clock clock;

    public String leer(HttpServletRequest req) {
        Cookie c = WebUtils.getCookie(req, props.cookie().nombre());
        return c == null ? null : c.getValue();
    }

    public String crear(Sesion sesion) {
        Duration vigencia = Duration.between(clock.instant(), sesion.expira());
        return base(sesion.refresco()).maxAge(vigencia.isNegative() ? Duration.ZERO : vigencia).build().toString();
    }

    public String borrar() {
        return base("").maxAge(Duration.ZERO).build().toString();
    }

    private ResponseCookie.ResponseCookieBuilder base(String valor) {
        return ResponseCookie.from(props.cookie().nombre(), valor)
                .httpOnly(true)
                .secure(props.cookie().segura())
                .sameSite("Strict")
                .path(props.cookie().ruta());
    }
}

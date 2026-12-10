package ec.coop.socios.auditoria;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Quién hace la operación: el claim {@code sub} del token.
 *
 * <p>Si quien llama es servicio-creditos (rol SISTEMA) puede indicar con {@value #CABECERA_ACTOR} a nombre de qué
 * usuario actúa, para que un desembolso o un pago quede atribuido a la persona y no solo al servicio. La cabecera se
 * ignora si el token no es de sistema: un asesor no puede hacerse pasar por otro. Sin cabecera (p. ej. el
 * reconciliador), el autor es el propio servicio.
 */
public class AutorDeLaOperacion implements AuditorAware<String> {

    public static final String CABECERA_ACTOR = "X-Actor";
    /** Mismo formato que los nombres de usuario de servicio-auth. */
    private static final Pattern USUARIO = Pattern.compile("^[a-zA-Z0-9._-]{1,50}$");

    @Override
    public Optional<String> getCurrentAuditor() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || !a.isAuthenticated() || "anonymousUser".equals(a.getName())) return Optional.empty();
        if (esSistema(a)) {
            String delegado = cabeceraActor();
            if (delegado != null && USUARIO.matcher(delegado).matches()) return Optional.of(delegado);
        }
        return Optional.ofNullable(a.getName());
    }

    private static boolean esSistema(Authentication a) {
        return a.getAuthorities().stream().anyMatch(g -> "ROLE_SISTEMA".equals(g.getAuthority()));
    }

    private static String cabeceraActor() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes sra) {
            HttpServletRequest req = sra.getRequest();
            return req.getHeader(CABECERA_ACTOR);
        }
        return null;
    }
}

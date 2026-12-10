package ec.coop.auth.sesion;

import ec.coop.auth.common.ClienteHttp;
import ec.coop.auth.common.SesionInvalidaException;
import ec.coop.auth.sesion.dto.CambioContrasenaRequest;
import ec.coop.auth.sesion.dto.LoginRequest;
import ec.coop.auth.sesion.dto.SesionResponse;
import ec.coop.auth.sesion.dto.UsuarioSesion;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class SesionController {

    /** Una página de otro sitio no puede agregar esta cabecera sin una petición CORS que el navegador bloquea. */
    static final String CABECERA_AJAX = "X-Requested-With";

    private final AutenticacionService service;
    private final CookieSesion cookie;

    @PostMapping("/login")
    public ResponseEntity<SesionResponse> ingresar(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        return conSesion(service.ingresar(req.usuario(), req.contrasena(), ClienteHttp.de(http)));
    }

    @PostMapping("/refresh")
    public ResponseEntity<?> renovar(HttpServletRequest http) {
        if (http.getHeader(CABECERA_AJAX) == null) return sinCabeceraAjax();
        try {
            return conSesion(service.renovar(cookie.leer(http), ClienteHttp.de(http)));
        } catch (SesionInvalidaException e) {
            ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, e.getMessage());
            pd.setTitle("Sesión expirada");
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).header(HttpHeaders.SET_COOKIE, cookie.borrar()).body(pd);
        }
    }

    @PostMapping("/logout")
    public ResponseEntity<?> salir(HttpServletRequest http) {
        if (http.getHeader(CABECERA_AJAX) == null) return sinCabeceraAjax();
        service.salir(cookie.leer(http), ClienteHttp.de(http));
        return ResponseEntity.noContent().header(HttpHeaders.SET_COOKIE, cookie.borrar()).build();
    }

    @GetMapping("/yo")
    public UsuarioSesion yo(@AuthenticationPrincipal Jwt jwt) {
        return service.yo(uid(jwt));
    }

    @PutMapping("/contrasena")
    public ResponseEntity<SesionResponse> cambiarContrasena(@AuthenticationPrincipal Jwt jwt,
                                                            @Valid @RequestBody CambioContrasenaRequest req,
                                                            HttpServletRequest http) {
        return conSesion(service.cambiarContrasena(uid(jwt), req.actual(), req.nueva(), ClienteHttp.de(http)));
    }

    private ResponseEntity<SesionResponse> conSesion(Sesion sesion) {
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.crear(sesion))
                .cacheControl(CacheControl.noStore())
                .body(sesion.respuesta());
    }

    private static Long uid(Jwt jwt) {
        Object uid = jwt.getClaim("uid");
        if (!(uid instanceof Number n)) throw new SesionInvalidaException(); // p. ej. un token de servicio
        return n.longValue();
    }

    private static ResponseEntity<ProblemDetail> sinCabeceraAjax() {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,
                "Falta la cabecera " + CABECERA_AJAX);
        pd.setTitle("Solicitud no permitida");
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(pd);
    }
}

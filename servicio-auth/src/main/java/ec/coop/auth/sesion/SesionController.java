package ec.coop.auth.sesion;

import ec.coop.auth.common.ClienteHttp;
import ec.coop.auth.common.SesionInvalidaException;
import ec.coop.auth.usuario.PoliticaContrasena;
import ec.coop.auth.sesion.dto.CambioContrasenaRequest;
import ec.coop.auth.sesion.dto.LoginRequest;
import ec.coop.auth.sesion.dto.SesionAbiertaResponse;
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

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class SesionController {

    /** Una página de otro sitio no puede agregar esta cabecera sin una petición CORS que el navegador bloquea. */
    static final String CABECERA_AJAX = "X-Requested-With";

    private final AutenticacionService service;
    private final SesionesAbiertas sesiones;
    private final PoliticaContrasena politica;
    private final CookieSesion cookie;

    @PostMapping("/login")
    public ResponseEntity<SesionResponse> ingresar(@Valid @RequestBody LoginRequest req, HttpServletRequest http) {
        return conSesion(service.ingresar(req.usuario(), req.contrasena(), ClienteHttp.de(http)));
    }

    /** El frontend consulta si debe mostrar el botón de invitado. */
    @GetMapping("/invitado")
    public java.util.Map<String, Boolean> invitadoDisponible() {
        return java.util.Map.of("habilitado", service.invitadoHabilitado());
    }

    @PostMapping("/invitado")
    public ResponseEntity<SesionResponse> ingresarComoInvitado(HttpServletRequest http) {
        return conSesion(service.ingresarComoInvitado(ClienteHttp.de(http)));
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

    /** Parámetros de la política de contraseña, para que el frontend avise mientras se escribe. */
    @GetMapping("/politica-contrasena")
    public PoliticaContrasena.Descripcion politica() {
        return politica.descripcion();
    }

    /** Sesiones abiertas del usuario en todos sus equipos; la de este equipo primero. */
    @GetMapping("/sesiones")
    public List<SesionAbiertaResponse> sesiones(@AuthenticationPrincipal Jwt jwt) {
        return sesiones.listar(uid(jwt), jwt.getClaimAsString("sid"));
    }

    @DeleteMapping("/sesiones/{id}")
    public ResponseEntity<Void> cerrarSesion(@AuthenticationPrincipal Jwt jwt, @PathVariable String id, HttpServletRequest http) {
        sesiones.cerrar(uid(jwt), jwt.getClaimAsString("sid"), id, ClienteHttp.de(http));
        return ResponseEntity.noContent().build();
    }

    /** Cierra todas las sesiones del usuario salvo la de este equipo. */
    @DeleteMapping("/sesiones")
    public Map<String, Integer> cerrarOtras(@AuthenticationPrincipal Jwt jwt, HttpServletRequest http) {
        return Map.of("cerradas", sesiones.cerrarOtras(uid(jwt), jwt.getClaimAsString("sid"), ClienteHttp.de(http)));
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

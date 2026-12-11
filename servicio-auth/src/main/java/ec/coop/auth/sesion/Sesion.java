package ec.coop.auth.sesion;

import ec.coop.auth.sesion.dto.SesionResponse;
import ec.coop.auth.sesion.dto.UsuarioSesion;

import java.time.Instant;

/** Resultado de abrir o renovar una sesión: el cuerpo para el cliente y el token de renovación para la cookie. */
public record Sesion(TokenEmitido acceso, String refresco, Instant expira, UsuarioSesion usuario) {

    public SesionResponse respuesta() {
        return new SesionResponse(acceso.valor(), "Bearer", acceso.expira(), expira, usuario);
    }
}

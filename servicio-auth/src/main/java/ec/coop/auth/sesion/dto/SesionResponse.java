package ec.coop.auth.sesion.dto;

import java.time.Instant;

/**
 * Respuesta de ingreso y renovación. El token de acceso va en el cuerpo (el frontend lo guarda en memoria);
 * el de renovación va solo en la cookie httpOnly, fuera del alcance de JavaScript.
 */
public record SesionResponse(String accessToken, String tipo, Instant expiraEn, Instant sesionExpiraEn, UsuarioSesion usuario) {}

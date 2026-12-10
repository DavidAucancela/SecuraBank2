package ec.coop.auth.sesion.dto;

import java.time.Instant;

/**
 * Una sesión abierta del usuario (una familia de tokens de renovación).
 *
 * @param id     familia de la sesión; sirve para cerrarla
 * @param actual si es la sesión desde la que se consulta (claim {@code sid} del token)
 */
public record SesionAbiertaResponse(String id, Instant iniciada, Instant ultimaActividad, Instant expiraEn,
                                    String ip, String agente, boolean actual) {}

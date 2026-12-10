package ec.coop.auth.usuario.dto;

/** Se muestra una sola vez al administrador; no se puede volver a consultar. */
public record ContrasenaTemporalResponse(UsuarioResponse usuario, String contrasenaTemporal) {}

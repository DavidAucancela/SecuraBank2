package ec.coop.auth.acceso;

public enum TipoEvento {
    INGRESO_EXITOSO,
    /** Entró con el botón de invitado (solo lectura). */
    INGRESO_INVITADO,
    INGRESO_FALLIDO,
    CUENTA_BLOQUEADA,
    INGRESO_RECHAZADO_POR_BLOQUEO,
    SESION_CERRADA,
    /** Se presentó un token de renovación ya usado: posible robo, se revocó la sesión. */
    SESION_REUTILIZADA,
    CONTRASENA_CAMBIADA,
    CAMBIO_CONTRASENA_FALLIDO,
    CONTRASENA_RESTABLECIDA,
    USUARIO_CREADO,
    USUARIO_ACTUALIZADO,
    USUARIO_DESBLOQUEADO,
    USUARIO_INACTIVADO,
    USUARIO_ACTIVADO,
    CLIENTE_RECHAZADO
}

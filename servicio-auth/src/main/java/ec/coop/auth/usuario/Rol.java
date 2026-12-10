package ec.coop.auth.usuario;

/**
 * Roles de las personas. ADMIN puede todo lo de ASESOR, más administrar usuarios,
 * inactivar socios y cerrar cuentas. INVITADO solo consulta (cuenta de demostración, ver {@code auth.invitado}).
 * SISTEMA no es de personas: lo reciben los clientes de servicio.
 */
public enum Rol {
    ADMIN,
    ASESOR,
    INVITADO
}

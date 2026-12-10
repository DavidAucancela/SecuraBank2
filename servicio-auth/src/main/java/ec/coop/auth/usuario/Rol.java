package ec.coop.auth.usuario;

/**
 * Roles de las personas. ADMIN puede todo lo de ASESOR, más administrar usuarios,
 * inactivar socios y cerrar cuentas. SISTEMA no es de personas: lo reciben los clientes de servicio.
 */
public enum Rol {
    ADMIN,
    ASESOR
}

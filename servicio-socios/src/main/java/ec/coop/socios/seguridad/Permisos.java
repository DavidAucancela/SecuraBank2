package ec.coop.socios.seguridad;

/**
 * Expresiones de @PreAuthorize por tipo de operación. ADMIN puede todo lo de ASESOR;
 * SISTEMA es el servicio de créditos (consulta y registra los movimientos de crédito).
 */
public final class Permisos {

    /** Consultas. */
    public static final String LECTURA = "hasAnyRole('ASESOR','ADMIN','SISTEMA','INVITADO')";
    /** Operación diaria de ventanilla y crédito. */
    public static final String OPERACION = "hasAnyRole('ASESOR','ADMIN')";
    /** Acciones de alto impacto: inactivar socios, cerrar cuentas. */
    public static final String ADMINISTRACION = "hasRole('ADMIN')";
    /** Solo el servicio de créditos. */
    public static final String SISTEMA = "hasRole('SISTEMA')";
    /** Depósitos y retiros: el tipo de movimiento decide quién puede (ver CuentaController). */
    public static final String MOVIMIENTO = "hasAnyRole('ASESOR','ADMIN','SISTEMA')";

    private Permisos() {}
}

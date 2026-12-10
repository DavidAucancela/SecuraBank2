package ec.coop.creditos.seguridad;

/** Expresiones de @PreAuthorize por tipo de operación. ADMIN puede todo lo de ASESOR. */
public final class Permisos {

    /** Consultas: también otros servicios con token de sistema. */
    public static final String LECTURA = "hasAnyRole('ASESOR','ADMIN','SISTEMA')";
    /** Simular, solicitar, aprobar, rechazar, desembolsar y cobrar cuotas. */
    public static final String OPERACION = "hasAnyRole('ASESOR','ADMIN')";

    private Permisos() {}
}

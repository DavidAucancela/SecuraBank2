package ec.coop.socios.common;

/** Violación de una regla de negocio (p. ej. saldo insuficiente). Responde 422. */
public class ReglaNegocioException extends RuntimeException {
    public ReglaNegocioException(String mensaje) { super(mensaje); }
}

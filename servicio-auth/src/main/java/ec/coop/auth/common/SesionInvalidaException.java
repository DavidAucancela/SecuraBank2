package ec.coop.auth.common;

/** Token de renovación ausente, vencido, revocado o reutilizado. Responde 401: hay que volver a ingresar. */
public class SesionInvalidaException extends RuntimeException {
    public SesionInvalidaException() { super("La sesión expiró; ingrese de nuevo"); }
}

package ec.coop.creditos.common;

/** El servicio de socios no respondió. Responde 503 para que el cliente reintente. */
public class ServicioNoDisponibleException extends RuntimeException {
    public ServicioNoDisponibleException(String mensaje, Throwable causa) { super(mensaje, causa); }
}

package ec.coop.auth.common;

/** Demasiados intentos fallidos. Responde 423 con los minutos que faltan. */
public class CuentaBloqueadaException extends RuntimeException {

    private final long minutos;

    public CuentaBloqueadaException(long minutos) {
        super("La cuenta está bloqueada por intentos fallidos. Intente de nuevo en " + minutos
                + (minutos == 1 ? " minuto" : " minutos") + " o pida el desbloqueo a un administrador.");
        this.minutos = minutos;
    }

    public long minutos() { return minutos; }
}

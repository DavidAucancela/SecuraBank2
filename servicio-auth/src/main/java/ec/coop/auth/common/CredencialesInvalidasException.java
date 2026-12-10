package ec.coop.auth.common;

/** Usuario inexistente, inactivo o contraseña incorrecta: el mensaje es el mismo para no revelar cuál. Responde 401. */
public class CredencialesInvalidasException extends RuntimeException {
    public CredencialesInvalidasException() { super("Usuario o contraseña incorrectos"); }
}

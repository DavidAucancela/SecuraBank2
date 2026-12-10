package ec.coop.auth.common;

/** Error de validación de un campo que depende del servidor (política de contraseña, usuario repetido...). Responde 400. */
public class CampoInvalidoException extends RuntimeException {

    private final String campo;

    public CampoInvalidoException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    public String campo() { return campo; }
}

package ec.coop.auth.usuario;

import ec.coop.auth.common.CampoInvalidoException;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;

/**
 * Política de contraseñas (NIST SP 800-63B): longitud antes que reglas de composición,
 * y rechazo de las previsibles. Sin caducidad periódica.
 */
@Component
public class PoliticaContrasena {

    public static final int MINIMO = 12;
    public static final int MAXIMO = 128;

    private static final Set<String> PREVISIBLES = Set.of(
            "securabank", "cooperativa", "contrasena", "contraseña", "password", "123456789", "qwertyuiop", "abcdefgh");

    /** @throws CampoInvalidoException en el campo indicado si no cumple */
    public void validar(String contrasena, String usuario, String campo) {
        if (contrasena == null || contrasena.length() < MINIMO) {
            throw new CampoInvalidoException(campo, "Debe tener al menos " + MINIMO + " caracteres");
        }
        if (contrasena.length() > MAXIMO) {
            throw new CampoInvalidoException(campo, "Debe tener como máximo " + MAXIMO + " caracteres");
        }
        String minusculas = contrasena.toLowerCase(Locale.ROOT);
        if (usuario != null && minusculas.contains(usuario.toLowerCase(Locale.ROOT))) {
            throw new CampoInvalidoException(campo, "No debe contener el nombre de usuario");
        }
        if (contrasena.chars().distinct().count() < 5) {
            throw new CampoInvalidoException(campo, "Use al menos 5 caracteres distintos");
        }
        for (String previsible : PREVISIBLES) {
            if (minusculas.contains(previsible)) {
                throw new CampoInvalidoException(campo, "Es demasiado previsible; evite palabras como «" + previsible + "»");
            }
        }
    }
}

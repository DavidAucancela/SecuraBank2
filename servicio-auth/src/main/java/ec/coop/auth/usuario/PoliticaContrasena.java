package ec.coop.auth.usuario;

import ec.coop.auth.common.CampoInvalidoException;
import org.springframework.stereotype.Component;

import java.util.List;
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
    public static final int MINIMO_DISTINTOS = 5;

    private static final Set<String> PREVISIBLES = Set.of(
            "securabank", "cooperativa", "contrasena", "contraseña", "password", "123456789", "qwertyuiop", "abcdefgh");

    /** Los parámetros de la política, para que el frontend avise mientras se escribe sin duplicarlos. */
    public Descripcion descripcion() {
        return new Descripcion(MINIMO, MAXIMO, MINIMO_DISTINTOS, PREVISIBLES.stream().sorted().toList());
    }

    public record Descripcion(int minimo, int maximo, int minimoDistintos, List<String> previsibles) {}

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
        if (contrasena.chars().distinct().count() < MINIMO_DISTINTOS) {
            throw new CampoInvalidoException(campo, "Use al menos " + MINIMO_DISTINTOS + " caracteres distintos");
        }
        for (String previsible : PREVISIBLES) {
            if (minusculas.contains(previsible)) {
                throw new CampoInvalidoException(campo, "Es demasiado previsible; evite palabras como «" + previsible + "»");
            }
        }
    }
}

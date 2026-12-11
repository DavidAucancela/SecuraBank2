package ec.coop.auth.usuario;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Contraseñas temporales legibles para dictar o copiar: cuatro grupos de cuatro, sin caracteres
 * que se confundan (0/O, 1/l/I). Unos 90 bits de entropía. Sirven solo para el primer ingreso.
 */
@Component
public class GeneradorContrasena {

    private static final String ALFABETO = "ABCDEFGHJKMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
    private final SecureRandom azar = new SecureRandom();

    public String generar() {
        var sb = new StringBuilder(19);
        for (int i = 0; i < 16; i++) {
            if (i > 0 && i % 4 == 0) sb.append('-');
            sb.append(ALFABETO.charAt(azar.nextInt(ALFABETO.length())));
        }
        return sb.toString();
    }
}

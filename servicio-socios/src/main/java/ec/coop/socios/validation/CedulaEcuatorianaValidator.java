package ec.coop.socios.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Valida la cédula con el algoritmo módulo 10 del Registro Civil:
 * 10 dígitos, provincia 01-24 (o 30 para ecuatorianos en el exterior),
 * tercer dígito menor a 6 y dígito verificador correcto.
 */
public class CedulaEcuatorianaValidator implements ConstraintValidator<CedulaEcuatoriana, String> {

    private static final int[] COEFICIENTES = {2, 1, 2, 1, 2, 1, 2, 1, 2};

    @Override
    public boolean isValid(String cedula, ConstraintValidatorContext ctx) {
        // null lo controla @NotBlank
        return cedula == null || esValida(cedula);
    }

    public static boolean esValida(String cedula) {
        if (cedula == null || !cedula.matches("\\d{10}")) return false;

        int provincia = Integer.parseInt(cedula.substring(0, 2));
        if ((provincia < 1 || provincia > 24) && provincia != 30) return false;
        if (cedula.charAt(2) - '0' >= 6) return false;

        int suma = 0;
        for (int i = 0; i < 9; i++) {
            int producto = (cedula.charAt(i) - '0') * COEFICIENTES[i];
            suma += producto > 9 ? producto - 9 : producto;
        }
        int verificador = (10 - suma % 10) % 10;
        return verificador == cedula.charAt(9) - '0';
    }
}

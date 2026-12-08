package ec.coop.socios.validation;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

class CedulaEcuatorianaValidatorTest {

    @ParameterizedTest
    @ValueSource(strings = {"1710034065", "0926687856", "1712345675", "0102030400"})
    void aceptaCedulasValidas(String cedula) {
        assertTrue(CedulaEcuatorianaValidator.esValida(cedula));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "1710034066", // verificador incorrecto
            "2510034065", // provincia 25 no existe
            "1770034065", // tercer dígito >= 6
            "171003406",  // 9 dígitos
            "17100340651",// 11 dígitos
            "17100340a5"  // no numérica
    })
    void rechazaCedulasInvalidas(String cedula) {
        assertFalse(CedulaEcuatorianaValidator.esValida(cedula));
    }

    @ParameterizedTest
    @NullAndEmptySource
    void rechazaNulaOVacia(String cedula) {
        assertFalse(CedulaEcuatorianaValidator.esValida(cedula));
    }
}

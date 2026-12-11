package ec.coop.auth.usuario;

import ec.coop.auth.common.CampoInvalidoException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PoliticaContrasenaTest {

    private final PoliticaContrasena politica = new PoliticaContrasena();

    private String error(String contrasena) {
        var e = assertThrows(CampoInvalidoException.class, () -> politica.validar(contrasena, "mlopez", "nueva"));
        assertEquals("nueva", e.campo());
        return e.getMessage();
    }

    @Test
    void exigeAlMenosDoceCaracteres() {
        assertTrue(error("Corta-123").contains("12"));
    }

    @Test
    void rechazaLaQueContieneElUsuario() {
        assertTrue(error("MLopez-del-banco-7").contains("usuario"));
    }

    @Test
    void rechazaLasPrevisibles() {
        assertTrue(error("MiCooperativa2026!").contains("previsible"));
        assertTrue(error("aaaaaaaaaaaaaa").contains("distintos"));
    }

    @Test
    void aceptaUnaFraseLarga() {
        assertDoesNotThrow(() -> politica.validar("lluvia de marzo en quito", "mlopez", "nueva"));
    }
}

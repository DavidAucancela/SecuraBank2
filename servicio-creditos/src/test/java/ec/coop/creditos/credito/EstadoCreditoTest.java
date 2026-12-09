package ec.coop.creditos.credito;

import ec.coop.creditos.common.ReglaNegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static ec.coop.creditos.credito.EstadoCredito.*;
import static org.junit.jupiter.api.Assertions.*;

class EstadoCreditoTest {

    @ParameterizedTest(name = "{0} → {1}")
    @CsvSource({"SOLICITADO, APROBADO", "SOLICITADO, RECHAZADO", "APROBADO, DESEMBOLSADO", "DESEMBOLSADO, CANCELADO"})
    void transicionesValidas(EstadoCredito desde, EstadoCredito hacia) {
        assertTrue(desde.puedePasarA(hacia));
    }

    @ParameterizedTest(name = "{0} ↛ {1}")
    @CsvSource({
            "SOLICITADO, DESEMBOLSADO", "SOLICITADO, CANCELADO", "APROBADO, RECHAZADO",
            "RECHAZADO, APROBADO", "DESEMBOLSADO, APROBADO", "CANCELADO, DESEMBOLSADO", "APROBADO, APROBADO"
    })
    void transicionesInvalidas(EstadoCredito desde, EstadoCredito hacia) {
        assertFalse(desde.puedePasarA(hacia));
    }

    @Test
    void estadosFinales() {
        assertTrue(RECHAZADO.esFinal());
        assertTrue(CANCELADO.esFinal());
        assertFalse(SOLICITADO.esFinal());
    }

    @Test
    void elCreditoRecorreElFlujoCompletoYNoRetrocede() {
        Credito c = new Credito();
        assertEquals(SOLICITADO, c.getEstado());
        c.transicionar(APROBADO);
        c.transicionar(DESEMBOLSADO);
        c.transicionar(CANCELADO);
        assertEquals(CANCELADO, c.getEstado());
        assertThrows(ReglaNegocioException.class, () -> c.transicionar(APROBADO));
    }

    @Test
    void noSePuedeDesembolsarSinAprobar() {
        Credito c = new Credito();
        var ex = assertThrows(ReglaNegocioException.class, () -> c.transicionar(DESEMBOLSADO));
        assertTrue(ex.getMessage().contains("SOLICITADO"));
        assertEquals(SOLICITADO, c.getEstado());
    }
}

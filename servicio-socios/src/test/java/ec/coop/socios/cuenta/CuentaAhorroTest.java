package ec.coop.socios.cuenta;

import ec.coop.socios.common.ReglaNegocioException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class CuentaAhorroTest {

    private CuentaAhorro cuenta;

    @BeforeEach
    void setUp() {
        cuenta = new CuentaAhorro();
        cuenta.setNumeroCuenta("4000000001");
        cuenta.setEstado(EstadoCuenta.ACTIVA);
        cuenta.setSaldo(new BigDecimal("100.00"));
    }

    @Test
    void depositoSumaAlSaldo() {
        assertEquals(new BigDecimal("150.50"), cuenta.aplicar(TipoMovimiento.DEPOSITO, new BigDecimal("50.50")));
    }

    @Test
    void retiroRestaDelSaldo() {
        assertEquals(new BigDecimal("0.00"), cuenta.aplicar(TipoMovimiento.RETIRO, new BigDecimal("100.00")));
    }

    @Test
    void retiroMayorAlSaldoFallaSinModificarlo() {
        assertThrows(ReglaNegocioException.class,
                () -> cuenta.aplicar(TipoMovimiento.PAGO_CREDITO, new BigDecimal("100.01")));
        assertEquals(new BigDecimal("100.00"), cuenta.getSaldo());
    }

    @Test
    void montoCeroONegativoFalla() {
        assertThrows(ReglaNegocioException.class, () -> cuenta.aplicar(TipoMovimiento.DEPOSITO, BigDecimal.ZERO));
        assertThrows(ReglaNegocioException.class, () -> cuenta.aplicar(TipoMovimiento.DEPOSITO, new BigDecimal("-1")));
    }

    @Test
    void cuentaCerradaNoAceptaMovimientos() {
        cuenta.setEstado(EstadoCuenta.CERRADA);
        assertThrows(ReglaNegocioException.class, () -> cuenta.aplicar(TipoMovimiento.DEPOSITO, BigDecimal.TEN));
    }
}

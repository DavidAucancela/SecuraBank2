package ec.coop.socios.cuenta;

import ec.coop.socios.common.ConflictoException;
import ec.coop.socios.common.ReglaNegocioException;
import ec.coop.socios.cuenta.dto.OperacionRequest;
import ec.coop.socios.cuenta.dto.ReversoRequest;
import ec.coop.socios.socio.SocioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CuentaServiceTest {

    @Mock CuentaAhorroRepository cuentas;
    @Mock MovimientoRepository movimientos;
    @Mock SocioRepository socios;

    CuentaService service;
    CuentaAhorro cuenta;

    @BeforeEach
    void setUp() {
        service = new CuentaService(cuentas, movimientos, socios,
                Clock.fixed(Instant.parse("2026-12-08T15:00:00Z"), ZoneOffset.UTC));
        cuenta = new CuentaAhorro();
        cuenta.setId(1L);
        cuenta.setNumeroCuenta("4000000001");
        cuenta.setEstado(EstadoCuenta.ACTIVA);
        cuenta.setSaldo(new BigDecimal("100.00"));
        lenient().when(cuentas.findByIdParaActualizar(1L)).thenReturn(Optional.of(cuenta));
    }

    private Movimiento movimiento(String txId, TipoMovimiento tipo, String monto) {
        Movimiento m = new Movimiento();
        m.setCuenta(cuenta);
        m.setTransaccionId(txId);
        m.setTipo(tipo);
        m.setMonto(new BigDecimal(monto));
        m.setSaldoResultante(cuenta.getSaldo());
        return m;
    }

    @Test
    void reintentoConMismoTransaccionIdNoDebitaDosVeces() {
        Movimiento previo = movimiento("tx-1", TipoMovimiento.RETIRO, "40.00");
        when(movimientos.findByTransaccionId("tx-1")).thenReturn(Optional.of(previo));

        var resp = service.retirar(1L, new OperacionRequest("tx-1", new BigDecimal("40.00"), null, null));

        assertEquals("tx-1", resp.transaccionId());
        assertEquals(new BigDecimal("100.00"), cuenta.getSaldo());
        verify(movimientos, never()).save(any());
    }

    @Test
    void mismoTransaccionIdConOtroMontoEsConflicto() {
        when(movimientos.findByTransaccionId("tx-1"))
                .thenReturn(Optional.of(movimiento("tx-1", TipoMovimiento.RETIRO, "40.00")));

        assertThrows(ConflictoException.class,
                () -> service.retirar(1L, new OperacionRequest("tx-1", new BigDecimal("41.00"), null, null)));
    }

    @Test
    void retiroNoAceptaTipoDeDeposito() {
        assertThrows(ReglaNegocioException.class, () -> service.retirar(1L,
                new OperacionRequest("tx-2", BigDecimal.TEN, TipoMovimiento.DEPOSITO, null)));
    }

    @Test
    void reversoDeUnDebitoDevuelveElDineroYMarcaElOriginal() {
        Movimiento original = movimiento("tx-pago", TipoMovimiento.PAGO_CREDITO, "30.00");
        when(movimientos.findByTransaccionId("tx-rev")).thenReturn(Optional.empty());
        when(movimientos.findByTransaccionId("tx-pago")).thenReturn(Optional.of(original));
        when(movimientos.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var resp = service.reversar(1L, new ReversoRequest("tx-rev", "tx-pago", "fallo en créditos"));

        assertEquals(TipoMovimiento.REVERSO_CREDITO, resp.tipo());
        assertEquals(new BigDecimal("130.00"), cuenta.getSaldo());
        assertTrue(original.isReversado());
    }

    @Test
    void noSePuedeReversarDosVeces() {
        Movimiento original = movimiento("tx-pago", TipoMovimiento.PAGO_CREDITO, "30.00");
        original.setReversado(true);
        when(movimientos.findByTransaccionId("tx-rev2")).thenReturn(Optional.empty());
        when(movimientos.findByTransaccionId("tx-pago")).thenReturn(Optional.of(original));

        assertThrows(ConflictoException.class,
                () -> service.reversar(1L, new ReversoRequest("tx-rev2", "tx-pago", null)));
    }
}

package ec.coop.creditos.pago;

import ec.coop.creditos.amortizacion.CuotaProyectada;
import ec.coop.creditos.common.ReglaNegocioException;
import ec.coop.creditos.common.ServicioNoDisponibleException;
import ec.coop.creditos.credito.Credito;
import ec.coop.creditos.credito.CreditoRepository;
import ec.coop.creditos.credito.EstadoCredito;
import ec.coop.creditos.socios.SociosClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Prueba la saga de pago aislada: los repositorios y el servicio de cuentas son mocks. */
@ExtendWith(MockitoExtension.class)
class PagoServiceTest {

    /** Ejecuta el callback directamente, sin base de datos. */
    static class TxDirecta extends TransactionTemplate {
        @Override
        public <T> T execute(TransactionCallback<T> action) {
            return action.doInTransaction(mock(TransactionStatus.class));
        }
    }

    @Mock CreditoRepository creditos;
    @Mock CuotaRepository cuotas;
    @Mock PagoRepository pagos;
    @Mock SociosClient socios;

    PagoService service;
    Credito credito;
    Cuota cuota;
    Pago pago;

    @BeforeEach
    void setUp() {
        service = new PagoService(creditos, cuotas, pagos, socios, new TxDirecta(),
                Clock.fixed(Instant.parse("2026-12-08T12:00:00Z"), ZoneOffset.UTC));

        credito = new Credito();
        credito.setId(7L);
        credito.setCuentaId(3L);
        credito.transicionar(EstadoCredito.APROBADO);
        credito.transicionar(EstadoCredito.DESEMBOLSADO);

        cuota = new Cuota(credito, new CuotaProyectada(1, LocalDate.of(2027, 1, 8),
                new BigDecimal("90.00"), new BigDecimal("10.00"), new BigDecimal("100.00"), BigDecimal.ZERO));
        pago = new Pago(7L, cuota, "tx1", Instant.parse("2026-12-08T11:59:00Z"));
        ReflectionTestUtils.setField(pago, "id", 1L);

        lenient().when(pagos.findById(1L)).thenReturn(Optional.of(pago));
        lenient().when(creditos.findById(7L)).thenReturn(Optional.of(credito));
        lenient().when(creditos.findByIdParaActualizar(7L)).thenReturn(Optional.of(credito));
    }

    @Test
    void pagoExitosoDeLaUltimaCuotaCancelaElCredito() {
        when(cuotas.existsByCreditoIdAndEstado(7L, EstadoCuota.PENDIENTE)).thenReturn(false);

        var resp = service.ejecutar(1L);

        verify(socios).debitarPago(eq(3L), eq("CRED-PAGO-tx1"), eq(new BigDecimal("100.00")), anyString());
        assertEquals(EstadoPago.CONFIRMADO, resp.estado());
        assertEquals(EstadoCuota.PAGADA, cuota.getEstado());
        assertEquals(EstadoCredito.CANCELADO, credito.getEstado());
    }

    @Test
    void pagoExitosoConCuotasRestantesMantieneElCreditoDesembolsado() {
        when(cuotas.existsByCreditoIdAndEstado(7L, EstadoCuota.PENDIENTE)).thenReturn(true);

        service.ejecutar(1L);

        assertEquals(EstadoCredito.DESEMBOLSADO, credito.getEstado());
    }

    @Test
    void saldoInsuficienteMarcaElPagoFallidoSinCompensar() {
        when(socios.debitarPago(anyLong(), anyString(), any(), anyString()))
                .thenThrow(new ReglaNegocioException("Saldo insuficiente"));

        assertThrows(ReglaNegocioException.class, () -> service.ejecutar(1L));

        assertEquals(EstadoPago.FALLIDO, pago.getEstado());
        assertEquals(EstadoCuota.PENDIENTE, cuota.getEstado());
        verify(socios, never()).reversar(anyLong(), anyString(), anyString(), anyString());
    }

    @Test
    void servicioCaidoDejaElPagoPendienteParaReintentar() {
        when(socios.debitarPago(anyLong(), anyString(), any(), anyString()))
                .thenThrow(new ServicioNoDisponibleException("timeout", null));

        assertThrows(ServicioNoDisponibleException.class, () -> service.ejecutar(1L));

        assertEquals(EstadoPago.PENDIENTE, pago.getEstado());
        assertEquals(EstadoCuota.PENDIENTE, cuota.getEstado());
    }

    @Test
    void siNoSePuedeRegistrarElPagoSeReversaElDebito() {
        cuota.marcarPagada(Instant.now());   // otra operación ya pagó la cuota

        assertThrows(ReglaNegocioException.class, () -> service.ejecutar(1L));

        verify(socios).reversar(eq(3L), eq("REV-CRED-PAGO-tx1"), eq("CRED-PAGO-tx1"), anyString());
        assertEquals(EstadoPago.REVERSADO, pago.getEstado());
    }

    @Test
    void siLaCompensacionFallaElPagoQuedaPendienteParaElReconciliador() {
        cuota.marcarPagada(Instant.now());
        when(socios.reversar(anyLong(), anyString(), anyString(), anyString()))
                .thenThrow(new ServicioNoDisponibleException("caído", null));

        assertThrows(ReglaNegocioException.class, () -> service.ejecutar(1L));

        assertEquals(EstadoPago.PENDIENTE, pago.getEstado());
    }

    @Test
    void reprocesarUnPagoConfirmadoNoVuelveADebitar() {
        pago.cambiarEstado(EstadoPago.CONFIRMADO, null, Instant.now());

        var resp = service.ejecutar(1L);

        assertEquals(EstadoPago.CONFIRMADO, resp.estado());
        verifyNoInteractions(socios);
    }
}

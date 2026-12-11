package ec.coop.socios.cuenta.dto;

import ec.coop.socios.cuenta.Movimiento;
import ec.coop.socios.cuenta.TipoMovimiento;

import java.math.BigDecimal;
import java.time.Instant;

public record MovimientoResponse(Long id, Long cuentaId, TipoMovimiento tipo, BigDecimal monto,
                                 BigDecimal saldoResultante, String transaccionId, String descripcion,
                                 boolean reversado, Instant fecha, String registradoPor) {
    public static MovimientoResponse de(Movimiento m) {
        return new MovimientoResponse(m.getId(), m.getCuenta().getId(), m.getTipo(), m.getMonto(),
                m.getSaldoResultante(), m.getTransaccionId(), m.getDescripcion(), m.isReversado(), m.getFecha(), m.getRegistradoPor());
    }
}

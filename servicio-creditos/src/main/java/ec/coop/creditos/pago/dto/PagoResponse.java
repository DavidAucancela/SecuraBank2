package ec.coop.creditos.pago.dto;

import ec.coop.creditos.pago.EstadoPago;
import ec.coop.creditos.pago.Pago;

import java.math.BigDecimal;
import java.time.Instant;

public record PagoResponse(Long id, Long creditoId, int numeroCuota, String transaccionId, BigDecimal monto,
                           EstadoPago estado, String detalle, String registradoPor, Instant creadoEn, Instant actualizadoEn) {
    public static PagoResponse de(Pago p) {
        return new PagoResponse(p.getId(), p.getCreditoId(), p.getCuota().getNumero(), p.getTransaccionId(),
                p.getMonto(), p.getEstado(), p.getDetalle(), p.getRegistradoPor(), p.getCreadoEn(), p.getActualizadoEn());
    }
}

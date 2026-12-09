package ec.coop.creditos.pago.dto;

import ec.coop.creditos.pago.Cuota;
import ec.coop.creditos.pago.EstadoCuota;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record CuotaResponse(int numero, LocalDate fechaVencimiento, BigDecimal capital, BigDecimal interes,
                            BigDecimal total, BigDecimal saldoCapital, EstadoCuota estado, Instant fechaPago) {
    public static CuotaResponse de(Cuota c) {
        return new CuotaResponse(c.getNumero(), c.getFechaVencimiento(), c.getCapital(), c.getInteres(),
                c.getTotal(), c.getSaldoCapital(), c.getEstado(), c.getFechaPago());
    }
}

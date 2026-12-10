package ec.coop.socios.cuenta.dto;

import ec.coop.socios.cuenta.CuentaAhorro;
import ec.coop.socios.cuenta.EstadoCuenta;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CuentaResponse(Long id, String numeroCuenta, Long socioId, BigDecimal saldo,
                             EstadoCuenta estado, LocalDate fechaApertura, String abiertaPor) {
    public static CuentaResponse de(CuentaAhorro c) {
        return new CuentaResponse(c.getId(), c.getNumeroCuenta(), c.getSocio().getId(),
                c.getSaldo(), c.getEstado(), c.getFechaApertura(), c.getAbiertaPor());
    }
}

package ec.coop.creditos.credito.dto;

import ec.coop.creditos.amortizacion.MetodoAmortizacion;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record SolicitudCreditoRequest(
        @NotNull Long socioId,
        @NotNull Long cuentaId,
        @NotNull Long productoId,
        @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal monto,
        @NotNull @Min(1) @Max(360) Integer plazoMeses,
        @NotNull MetodoAmortizacion metodo
) {}

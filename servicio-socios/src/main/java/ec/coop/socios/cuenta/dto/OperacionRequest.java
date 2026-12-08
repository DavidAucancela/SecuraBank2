package ec.coop.socios.cuenta.dto;

import ec.coop.socios.cuenta.TipoMovimiento;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

/**
 * Depósito o retiro. El cliente genera transaccionId (UUID) una sola vez por operación
 * y lo reenvía en cada reintento: así un timeout no produce un doble débito.
 * tipo es opcional: por defecto DEPOSITO o RETIRO; créditos envía DESEMBOLSO_CREDITO o PAGO_CREDITO.
 */
public record OperacionRequest(
        @NotBlank @Size(max = 64) String transaccionId,
        @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal monto,
        TipoMovimiento tipo,
        @Size(max = 255) String descripcion
) {}

package ec.coop.socios.cuenta.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Compensación: anula el movimiento transaccionOriginalId con un movimiento contrario. */
public record ReversoRequest(
        @NotBlank @Size(max = 64) String transaccionId,
        @NotBlank @Size(max = 64) String transaccionOriginalId,
        @Size(max = 255) String motivo
) {}

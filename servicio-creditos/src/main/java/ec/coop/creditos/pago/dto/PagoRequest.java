package ec.coop.creditos.pago.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** El cliente genera transaccionId (UUID) una vez y lo reenvía en cada reintento. */
public record PagoRequest(
        @NotBlank @Size(max = 50) @Pattern(regexp = "[A-Za-z0-9-]+", message = "solo letras, dígitos y guiones")
        String transaccionId
) {}

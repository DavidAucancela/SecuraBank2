package ec.coop.socios.socio.dto;

import ec.coop.socios.validation.CedulaEcuatoriana;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CrearSocioRequest(
        @NotBlank @CedulaEcuatoriana String cedula,
        @NotBlank @Size(max = 100) String nombres,
        @NotBlank @Size(max = 100) String apellidos,
        @Email @Size(max = 150) String email,
        @Pattern(regexp = "^0\\d{8,9}$", message = "teléfono inválido") String telefono,
        @NotNull @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal ingresosMensuales
) {}

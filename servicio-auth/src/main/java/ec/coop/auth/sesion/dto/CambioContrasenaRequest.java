package ec.coop.auth.sesion.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CambioContrasenaRequest(
        @NotBlank(message = "Ingrese la contraseña actual") @Size(max = 128) String actual,
        @NotBlank(message = "Ingrese la nueva contraseña") @Size(max = 128) String nueva
) {}

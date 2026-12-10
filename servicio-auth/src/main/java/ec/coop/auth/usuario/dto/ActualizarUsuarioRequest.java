package ec.coop.auth.usuario.dto;

import ec.coop.auth.usuario.Rol;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record ActualizarUsuarioRequest(
        @NotBlank(message = "Ingrese el nombre") @Size(max = 120) String nombre,
        @Email(message = "Correo inválido") @Size(max = 120) String email,
        @NotEmpty(message = "Elija al menos un rol") Set<Rol> roles
) {}

package ec.coop.auth.usuario.dto;

import ec.coop.auth.usuario.Rol;
import jakarta.validation.constraints.*;

import java.util.Set;

public record CrearUsuarioRequest(
        @NotBlank(message = "Ingrese el usuario")
        @Pattern(regexp = "^[a-zA-Z0-9._-]{3,50}$", message = "De 3 a 50 caracteres: letras, números, punto, guion o guion bajo")
        String usuario,
        @NotBlank(message = "Ingrese el nombre") @Size(max = 120) String nombre,
        @Email(message = "Correo inválido") @Size(max = 120) String email,
        @NotEmpty(message = "Elija al menos un rol") Set<Rol> roles
) {}

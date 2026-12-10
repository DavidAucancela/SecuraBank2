package ec.coop.auth.usuario.dto;

import ec.coop.auth.usuario.Usuario;

import java.time.Instant;
import java.util.List;

public record UsuarioResponse(
        Long id, String usuario, String nombre, String email, List<String> roles,
        boolean activo, boolean debeCambiarContrasena, Instant bloqueadoHasta, Instant ultimoAcceso, Instant creadoEn
) {
    public static UsuarioResponse de(Usuario u, Instant ahora) {
        return new UsuarioResponse(u.getId(), u.getUsuario(), u.getNombre(), u.getEmail(),
                u.getRoles().stream().map(Enum::name).sorted().toList(), u.isActivo(), u.isDebeCambiarContrasena(),
                u.bloqueado(ahora) ? u.getBloqueadoHasta() : null, u.getUltimoAcceso(), u.getCreadoEn());
    }
}

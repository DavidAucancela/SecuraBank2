package ec.coop.auth.sesion.dto;

import ec.coop.auth.usuario.Usuario;

import java.util.List;

/** Lo que el frontend necesita saber del usuario que ingresó. */
public record UsuarioSesion(Long id, String usuario, String nombre, List<String> roles, boolean debeCambiarContrasena) {

    public static UsuarioSesion de(Usuario u) {
        return new UsuarioSesion(u.getId(), u.getUsuario(), u.getNombre(),
                u.getRoles().stream().map(Enum::name).sorted().toList(), u.isDebeCambiarContrasena());
    }
}

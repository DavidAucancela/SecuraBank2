package ec.coop.auth.usuario;

import ec.coop.auth.acceso.RegistroAccesos;
import ec.coop.auth.acceso.TipoEvento;
import ec.coop.auth.common.CampoInvalidoException;
import ec.coop.auth.common.RecursoNoEncontradoException;
import ec.coop.auth.common.ReglaNegocioException;
import ec.coop.auth.sesion.SesionTokenRepository;
import ec.coop.auth.usuario.dto.ActualizarUsuarioRequest;
import ec.coop.auth.usuario.dto.ContrasenaTemporalResponse;
import ec.coop.auth.usuario.dto.CrearUsuarioRequest;
import ec.coop.auth.usuario.dto.UsuarioResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;

/**
 * Administración de usuarios. Siempre debe quedar al menos un administrador activo,
 * y nadie puede quitarse a sí mismo el rol ADMIN ni inactivarse.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarios;
    private final SesionTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final GeneradorContrasena generador;
    private final RegistroAccesos accesos;
    private final Clock clock;

    @Transactional(readOnly = true)
    public Page<UsuarioResponse> listar(String texto, Pageable pageable) {
        String filtro = texto == null || texto.isBlank() ? null : "%" + texto.trim().toLowerCase(Locale.ROOT) + "%";
        Instant ahora = clock.instant();
        return usuarios.buscar(filtro, pageable).map(u -> UsuarioResponse.de(u, ahora));
    }

    @Transactional(readOnly = true)
    public UsuarioResponse obtener(Long id) {
        return UsuarioResponse.de(buscar(id), clock.instant());
    }

    public ContrasenaTemporalResponse crear(CrearUsuarioRequest req, String actor, String ip) {
        String nombreUsuario = req.usuario().trim().toLowerCase(Locale.ROOT);
        if (usuarios.existsByUsuario(nombreUsuario)) {
            throw new CampoInvalidoException("usuario", "Ya existe un usuario con ese nombre");
        }
        Instant ahora = clock.instant();
        String temporal = generador.generar();
        Usuario u = usuarios.save(new Usuario(nombreUsuario, req.nombre().trim(), vacioANulo(req.email()),
                req.roles(), encoder.encode(temporal), ahora));
        accesos.registrar(TipoEvento.USUARIO_CREADO, u.getUsuario(), actor, ip, "Roles: " + roles(u));
        return new ContrasenaTemporalResponse(UsuarioResponse.de(u, ahora), temporal);
    }

    public UsuarioResponse actualizar(Long id, ActualizarUsuarioRequest req, String actor, String ip) {
        Usuario u = buscarParaModificar(id);
        boolean pierdeAdmin = u.esAdmin() && !req.roles().contains(Rol.ADMIN);
        if (pierdeAdmin && Objects.equals(u.getUsuario(), actor)) {
            throw new ReglaNegocioException("No puede quitarse a sí mismo el rol de administrador");
        }
        if (pierdeAdmin && u.isActivo()) exigirOtroAdmin();
        String antes = roles(u);
        u.setNombre(req.nombre().trim());
        u.setEmail(vacioANulo(req.email()));
        u.asignarRoles(req.roles());
        String despues = roles(u);
        accesos.registrar(TipoEvento.USUARIO_ACTUALIZADO, u.getUsuario(), actor, ip,
                antes.equals(despues) ? "Datos personales" : "Roles: " + antes + " → " + despues);
        return UsuarioResponse.de(u, clock.instant());
    }

    public UsuarioResponse inactivar(Long id, String actor, String ip) {
        Usuario u = buscarParaModificar(id);
        if (Objects.equals(u.getUsuario(), actor)) throw new ReglaNegocioException("No puede inactivarse a sí mismo");
        if (!u.isActivo()) return UsuarioResponse.de(u, clock.instant());
        if (u.esAdmin()) exigirOtroAdmin();
        Instant ahora = clock.instant();
        u.setActivo(false);
        tokens.revocarDeUsuario(u.getId(), ahora);
        accesos.registrar(TipoEvento.USUARIO_INACTIVADO, u.getUsuario(), actor, ip, null);
        return UsuarioResponse.de(u, ahora);
    }

    public UsuarioResponse activar(Long id, String actor, String ip) {
        Usuario u = buscarParaModificar(id);
        if (!u.isActivo()) {
            u.setActivo(true);
            accesos.registrar(TipoEvento.USUARIO_ACTIVADO, u.getUsuario(), actor, ip, null);
        }
        return UsuarioResponse.de(u, clock.instant());
    }

    public UsuarioResponse desbloquear(Long id, String actor, String ip) {
        Usuario u = buscarParaModificar(id);
        u.desbloquear();
        accesos.registrar(TipoEvento.USUARIO_DESBLOQUEADO, u.getUsuario(), actor, ip, null);
        return UsuarioResponse.de(u, clock.instant());
    }

    /** Nueva contraseña temporal: cierra todas sus sesiones y exige cambiarla al ingresar. */
    public ContrasenaTemporalResponse restablecerContrasena(Long id, String actor, String ip) {
        Usuario u = buscarParaModificar(id);
        Instant ahora = clock.instant();
        String temporal = generador.generar();
        u.asignarContrasenaTemporal(encoder.encode(temporal), ahora);
        tokens.revocarDeUsuario(u.getId(), ahora);
        accesos.registrar(TipoEvento.CONTRASENA_RESTABLECIDA, u.getUsuario(), actor, ip, null);
        return new ContrasenaTemporalResponse(UsuarioResponse.de(u, ahora), temporal);
    }

    private void exigirOtroAdmin() {
        if (usuarios.contarActivosConRol(Rol.ADMIN) <= 1) {
            throw new ReglaNegocioException("Debe quedar al menos un administrador activo");
        }
    }

    private Usuario buscar(Long id) {
        return usuarios.findById(id).orElseThrow(() -> new RecursoNoEncontradoException("Usuario " + id + " no existe"));
    }

    private Usuario buscarParaModificar(Long id) {
        return usuarios.buscarParaModificar(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Usuario " + id + " no existe"));
    }

    private static String roles(Usuario u) {
        return String.join(", ", u.getRoles().stream().map(Enum::name).sorted().toList());
    }

    private static String vacioANulo(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}

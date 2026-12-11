package ec.coop.auth.usuario;

import ec.coop.auth.config.AuthProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Set;
import java.util.UUID;

/**
 * Con {@code auth.invitado.habilitado}, deja la cuenta de invitado lista: solo rol INVITADO, activa y con una
 * contraseña aleatoria que nadie conoce (se entra únicamente con el botón, nunca escribiendo credenciales).
 * Si ya existía un usuario con ese nombre, se le quitan los demás roles: el nombre queda reservado.
 */
@Component
@org.springframework.core.annotation.Order(2)
@RequiredArgsConstructor
@Slf4j
public class InvitadoInicial implements ApplicationRunner {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final AuthProperties props;
    private final Clock clock;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        var cfg = props.invitado();
        if (!cfg.habilitado()) return;
        Usuario u = usuarios.buscarParaIngreso(cfg.usuario()).orElse(null);
        if (u == null) {
            u = new Usuario(cfg.usuario(), "Invitado", null, Set.of(Rol.INVITADO),
                    encoder.encode(UUID.randomUUID() + "-" + UUID.randomUUID()), clock.instant());
            u.cambiarContrasena(u.getContrasenaHash(), clock.instant());   // sin cambio obligatorio
            try {
                usuarios.saveAndFlush(u);
            } catch (DataIntegrityViolationException e) {
                return;   // otra instancia lo creó al mismo tiempo
            }
            log.warn("Acceso de invitado HABILITADO: el usuario '{}' puede consultar todos los datos. "
                    + "Úselo solo con datos de prueba.", cfg.usuario());
            return;
        }
        if (!u.getRoles().equals(Set.of(Rol.INVITADO)) || !u.isActivo()) {
            u.asignarRoles(Set.of(Rol.INVITADO));
            u.setActivo(true);
            log.warn("El usuario '{}' quedó como invitado (solo lectura): el nombre está reservado", cfg.usuario());
        }
    }
}

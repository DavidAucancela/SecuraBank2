package ec.coop.auth.usuario;

import ec.coop.auth.acceso.RegistroAccesos;
import ec.coop.auth.acceso.TipoEvento;
import ec.coop.auth.config.AuthProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.Clock;
import java.util.Locale;
import java.util.Set;

/**
 * Crea el primer administrador si la base está vacía, con la contraseña de ADMIN_CONTRASENA_INICIAL.
 * Si no está definida, genera una y la escribe una sola vez en el log. En ambos casos es temporal:
 * hay que cambiarla en el primer ingreso.
 */
@Slf4j
@Component
// Antes que InvitadoInicial: el administrador solo se crea si aún no hay ningún usuario
@org.springframework.core.annotation.Order(1)
@RequiredArgsConstructor
public class AdminInicial implements ApplicationRunner {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;
    private final GeneradorContrasena generador;
    private final RegistroAccesos accesos;
    private final AuthProperties props;
    private final Clock clock;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (usuarios.count() > 0) return;
        String usuario = props.admin().usuario().trim().toLowerCase(Locale.ROOT);
        boolean generada = !StringUtils.hasText(props.admin().contrasenaInicial());
        String contrasena = generada ? generador.generar() : props.admin().contrasenaInicial();
        try {
            usuarios.saveAndFlush(new Usuario(usuario, props.admin().nombre(), null, Set.of(Rol.ADMIN),
                    encoder.encode(contrasena), clock.instant()));
        } catch (DataIntegrityViolationException e) {
            return; // otra instancia lo creó al mismo tiempo
        }
        accesos.registrar(TipoEvento.USUARIO_CREADO, usuario, "sistema", null, "Administrador inicial");
        if (generada) {
            log.warn("Administrador inicial '{}' creado con contraseña temporal {} (defina ADMIN_CONTRASENA_INICIAL para elegirla)",
                    usuario, contrasena);
        } else {
            log.info("Administrador inicial '{}' creado; deberá cambiar la contraseña en el primer ingreso", usuario);
        }
    }
}

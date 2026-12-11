package ec.coop.auth.sesion;

import ec.coop.auth.acceso.RegistroAccesos;
import ec.coop.auth.acceso.TipoEvento;
import ec.coop.auth.common.*;
import ec.coop.auth.config.AuthProperties;
import ec.coop.auth.usuario.PoliticaContrasena;
import ec.coop.auth.usuario.Rol;
import ec.coop.auth.usuario.Usuario;
import ec.coop.auth.usuario.UsuarioRepository;
import ec.coop.auth.sesion.dto.UsuarioSesion;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Ingreso, renovación, salida y cambio de contraseña.
 *
 * Las excepciones de autenticación no deshacen la transacción: el contador de intentos, el bloqueo,
 * la revocación de una sesión reutilizada y la bitácora tienen que quedar guardados aunque se responda error.
 * (CampoInvalidoException incluida: un fallo en la contraseña actual al cambiarla también cuenta como intento.)
 */
@Service
@Transactional(noRollbackFor = {CredencialesInvalidasException.class, CuentaBloqueadaException.class,
        SesionInvalidaException.class, CampoInvalidoException.class})
public class AutenticacionService {

    private final UsuarioRepository usuarios;
    private final SesionTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final EmisorTokens emisor;
    private final RegistroAccesos accesos;
    private final PoliticaContrasena politica;
    private final AuthProperties props;
    private final Clock clock;
    private final SecureRandom azar = new SecureRandom();
    /** Para usuarios inexistentes se verifica contra este hash: el tiempo de respuesta no revela si el usuario existe. */
    private final String hashSenuelo;

    public AutenticacionService(UsuarioRepository usuarios, SesionTokenRepository tokens, PasswordEncoder encoder,
                                EmisorTokens emisor, RegistroAccesos accesos, PoliticaContrasena politica,
                                AuthProperties props, Clock clock) {
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.encoder = encoder;
        this.emisor = emisor;
        this.accesos = accesos;
        this.politica = politica;
        this.props = props;
        this.clock = clock;
        this.hashSenuelo = encoder.encode(UUID.randomUUID().toString());
    }

    public Sesion ingresar(String usuarioIngresado, String contrasena, ClienteHttp cliente) {
        String nombre = normalizar(usuarioIngresado);
        Instant ahora = clock.instant();
        Usuario u = usuarios.buscarParaIngreso(nombre).orElse(null);

        if (u == null || !u.isActivo()) {
            encoder.matches(contrasena, hashSenuelo);
            accesos.registrar(TipoEvento.INGRESO_FALLIDO, nombre, null, cliente.ip(),
                    u == null ? "Usuario inexistente" : "Usuario inactivo");
            throw new CredencialesInvalidasException();
        }
        if (u.bloqueado(ahora)) {
            // No se verifica la contraseña: durante el bloqueo no hay forma de seguir probando
            accesos.registrar(TipoEvento.INGRESO_RECHAZADO_POR_BLOQUEO, nombre, null, cliente.ip(), null);
            throw new CuentaBloqueadaException(u.minutosDeBloqueo(ahora));
        }
        if (!encoder.matches(contrasena, u.getContrasenaHash())) {
            boolean bloqueada = u.registrarFallo(ahora, props.bloqueo().intentos(), props.bloqueo().duracion());
            if (bloqueada) {
                accesos.registrar(TipoEvento.CUENTA_BLOQUEADA, nombre, null, cliente.ip(),
                        props.bloqueo().intentos() + " intentos fallidos");
                throw new CuentaBloqueadaException(u.minutosDeBloqueo(ahora));
            }
            accesos.registrar(TipoEvento.INGRESO_FALLIDO, nombre, null, cliente.ip(),
                    "Contraseña incorrecta (intento " + u.getIntentosFallidos() + ")");
            throw new CredencialesInvalidasException();
        }

        if (encoder.upgradeEncoding(u.getContrasenaHash())) u.actualizarHash(encoder.encode(contrasena));
        u.registrarAcceso(ahora);
        accesos.registrar(TipoEvento.INGRESO_EXITOSO, nombre, null, cliente.ip(), cliente.agente());
        return abrir(u, UUID.randomUUID().toString(), ahora.plus(props.sesionTtl()), cliente, ahora);
    }

    /**
     * Ingreso del invitado: sin contraseña, solo lectura y con una sesión corta (que la renovación no extiende).
     * Si no está habilitado responde como si el recurso no existiera.
     */
    public Sesion ingresarComoInvitado(ClienteHttp cliente) {
        var cfg = props.invitado();
        if (!cfg.habilitado()) throw new RecursoNoEncontradoException("El acceso de invitado no está habilitado");
        Instant ahora = clock.instant();
        Usuario u = usuarios.buscarParaIngreso(cfg.usuario()).filter(Usuario::isActivo)
                .filter(x -> x.getRoles().equals(Set.of(Rol.INVITADO)))
                .orElseThrow(() -> new RecursoNoEncontradoException("El acceso de invitado no está disponible"));
        accesos.registrar(TipoEvento.INGRESO_INVITADO, u.getUsuario(), null, cliente.ip(), cliente.agente());
        return abrir(u, UUID.randomUUID().toString(), ahora.plus(cfg.sesionTtl()), cliente, ahora);
    }

    public boolean invitadoHabilitado() {
        return props.invitado().habilitado();
    }

    /**
     * Rota el token de renovación: el presentado queda usado y se entrega uno nuevo de la misma familia.
     * Si llega uno ya usado (fuera del margen de gracia) es señal de robo: se revoca toda la familia.
     */
    public Sesion renovar(String valor, ClienteHttp cliente) {
        if (valor == null || valor.isBlank()) throw new SesionInvalidaException();
        Instant ahora = clock.instant();
        SesionToken t = tokens.buscarPorHash(hash(valor)).orElseThrow(SesionInvalidaException::new);
        if (!t.vigente(ahora)) throw new SesionInvalidaException();

        Usuario u = usuarios.findById(t.getUsuarioId()).orElseThrow(SesionInvalidaException::new);
        if (t.getUsadoEn() != null && t.getUsadoEn().plus(props.graciaRenovacion()).isBefore(ahora)) {
            tokens.revocarFamilia(t.getFamilia(), ahora);
            accesos.registrar(TipoEvento.SESION_REUTILIZADA, u.getUsuario(), null, cliente.ip(),
                    "Token de renovación ya usado; se cerró la sesión");
            throw new SesionInvalidaException();
        }
        if (!u.isActivo()) {
            tokens.revocarFamilia(t.getFamilia(), ahora);
            throw new SesionInvalidaException();
        }
        t.marcarUsado(ahora);
        return abrir(u, t.getFamilia(), t.getExpiraEn(), cliente, ahora);
    }

    public void salir(String valor, ClienteHttp cliente) {
        if (valor == null || valor.isBlank()) return;
        Instant ahora = clock.instant();
        tokens.buscarPorHash(hash(valor)).filter(t -> t.getRevocadoEn() == null).ifPresent(t -> {
            tokens.revocarFamilia(t.getFamilia(), ahora);
            String usuario = usuarios.findById(t.getUsuarioId()).map(Usuario::getUsuario).orElse(null);
            accesos.registrar(TipoEvento.SESION_CERRADA, usuario, null, cliente.ip(), null);
        });
    }

    /**
     * Cambia la contraseña, cierra las demás sesiones del usuario y abre una nueva con todos sus roles.
     * Equivocarse en la contraseña actual cuenta como intento fallido: con una sesión robada no se puede
     * probar contraseñas sin límite. Al llegar al máximo, la cuenta se bloquea y se cierran todas sus sesiones.
     */
    public Sesion cambiarContrasena(Long usuarioId, String actual, String nueva, ClienteHttp cliente) {
        Instant ahora = clock.instant();
        Usuario u = usuarios.buscarParaModificar(usuarioId).filter(Usuario::isActivo)
                .orElseThrow(SesionInvalidaException::new);
        if (u.getRoles().contains(Rol.INVITADO)) {
            throw new ReglaNegocioException("La cuenta de invitado no tiene contraseña que cambiar");
        }
        if (u.bloqueado(ahora)) throw new CuentaBloqueadaException(u.minutosDeBloqueo(ahora));
        if (!encoder.matches(actual, u.getContrasenaHash())) {
            int maximo = props.bloqueo().intentos();
            if (u.registrarFallo(ahora, maximo, props.bloqueo().duracion())) {
                tokens.revocarDeUsuario(u.getId(), ahora);
                accesos.registrar(TipoEvento.CUENTA_BLOQUEADA, u.getUsuario(), null, cliente.ip(),
                        maximo + " intentos fallidos al cambiar la contraseña; se cerraron sus sesiones");
                throw new CuentaBloqueadaException(u.minutosDeBloqueo(ahora));
            }
            int quedan = maximo - u.getIntentosFallidos();
            accesos.registrar(TipoEvento.CAMBIO_CONTRASENA_FALLIDO, u.getUsuario(), null, cliente.ip(),
                    "Contraseña actual incorrecta (intento " + u.getIntentosFallidos() + ")");
            throw new CampoInvalidoException("actual", "La contraseña actual no es correcta. "
                    + (quedan == 1 ? "Le queda 1 intento" : "Le quedan " + quedan + " intentos")
                    + " antes de que la cuenta se bloquee");
        }
        politica.validar(nueva, u.getUsuario(), "nueva");
        if (encoder.matches(nueva, u.getContrasenaHash())) {
            throw new CampoInvalidoException("nueva", "Debe ser distinta de la actual");
        }
        u.cambiarContrasena(encoder.encode(nueva), ahora);
        tokens.revocarDeUsuario(u.getId(), ahora);
        accesos.registrar(TipoEvento.CONTRASENA_CAMBIADA, u.getUsuario(), null, cliente.ip(), null);
        return abrir(u, UUID.randomUUID().toString(), ahora.plus(props.sesionTtl()), cliente, ahora);
    }

    @Transactional(readOnly = true)
    public UsuarioSesion yo(Long usuarioId) {
        return usuarios.findById(usuarioId).filter(Usuario::isActivo).map(UsuarioSesion::de)
                .orElseThrow(SesionInvalidaException::new);
    }

    private Sesion abrir(Usuario u, String familia, Instant expira, ClienteHttp cliente, Instant ahora) {
        byte[] bytes = new byte[32];
        azar.nextBytes(bytes);
        String valor = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(new SesionToken(u.getId(), familia, hash(valor), ahora, expira, cliente.ip(), cliente.agente()));
        return new Sesion(emisor.acceso(u, familia), valor, expira, UsuarioSesion.de(u));
    }

    static String normalizar(String usuario) {
        return usuario == null ? "" : usuario.trim().toLowerCase(Locale.ROOT);
    }

    static String hash(String valor) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(valor.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}

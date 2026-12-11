package ec.coop.auth.sesion;

import ec.coop.auth.acceso.RegistroAccesos;
import ec.coop.auth.acceso.TipoEvento;
import ec.coop.auth.common.ClienteHttp;
import ec.coop.auth.common.RecursoNoEncontradoException;
import ec.coop.auth.common.ReglaNegocioException;
import ec.coop.auth.sesion.dto.SesionAbiertaResponse;
import ec.coop.auth.usuario.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Las sesiones abiertas del propio usuario: verlas y cerrar las de otros equipos.
 * Cerrar una sesión revoca su token de renovación; su token de acceso vence solo (como mucho 10 min).
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class SesionesAbiertas {

    /** Margen antes de borrar una sesión vencida: por si se consulta un incidente reciente. */
    static final Duration RETENCION = Duration.ofDays(7);

    private final SesionTokenRepository tokens;
    private final UsuarioRepository usuarios;
    private final RegistroAccesos accesos;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<SesionAbiertaResponse> listar(Long usuarioId, String sesionActual) {
        Instant ahora = clock.instant();
        // Por familia, el token más reciente (en el margen de gracia puede haber dos sin usar)
        Map<String, SesionToken> ultimos = new LinkedHashMap<>();
        for (SesionToken t : tokens.vigentesDeUsuario(usuarioId, ahora)) ultimos.putIfAbsent(t.getFamilia(), t);
        if (ultimos.isEmpty()) return List.of();

        Map<String, Instant> inicios = new LinkedHashMap<>();
        for (Object[] fila : tokens.inicios(ultimos.keySet())) inicios.put((String) fila[0], (Instant) fila[1]);

        return ultimos.values().stream()
                .map(t -> new SesionAbiertaResponse(t.getFamilia(), inicios.getOrDefault(t.getFamilia(), t.getCreadoEn()),
                        t.getCreadoEn(), t.getExpiraEn(), t.getIp(), t.getAgente(),
                        Objects.equals(t.getFamilia(), sesionActual)))
                // Primero la de este equipo, después las más recientes
                .sorted((a, b) -> a.actual() != b.actual() ? (a.actual() ? -1 : 1) : b.ultimaActividad().compareTo(a.ultimaActividad()))
                .toList();
    }

    public void cerrar(Long usuarioId, String sesionActual, String id, ClienteHttp cliente) {
        if (Objects.equals(id, sesionActual)) {
            throw new ReglaNegocioException("Para cerrar la sesión de este equipo use «Cerrar sesión»");
        }
        Instant ahora = clock.instant();
        if (tokens.revocarFamiliaDe(id, usuarioId, ahora) == 0) {
            throw new RecursoNoEncontradoException("La sesión no existe o ya estaba cerrada");
        }
        accesos.registrar(TipoEvento.SESION_CERRADA, nombre(usuarioId), null, cliente.ip(), "Cerrada desde otro equipo");
    }

    /** @return cuántas sesiones se cerraron */
    public int cerrarOtras(Long usuarioId, String sesionActual, ClienteHttp cliente) {
        Instant ahora = clock.instant();
        long sesiones = tokens.vigentesDeUsuario(usuarioId, ahora).stream()
                .map(SesionToken::getFamilia).filter(f -> !Objects.equals(f, sesionActual)).distinct().count();
        tokens.revocarOtrasDe(usuarioId, sesionActual == null ? "" : sesionActual, ahora);
        if (sesiones > 0) {
            accesos.registrar(TipoEvento.SESION_CERRADA, nombre(usuarioId), null, cliente.ip(),
                    sesiones == 1 ? "1 sesión cerrada desde otro equipo" : sesiones + " sesiones cerradas desde otro equipo");
        }
        return (int) sesiones;
    }

    /** Cada noche borra los tokens de sesiones vencidas hace más de una semana: la tabla no crece sin límite. */
    @Scheduled(cron = "${auth.limpieza-cron:0 30 3 * * *}")
    public void limpiar() {
        int borrados = tokens.borrarVencidas(clock.instant().minus(RETENCION));
        if (borrados > 0) log.info("Limpieza de sesiones: {} tokens vencidos borrados", borrados);
    }

    private String nombre(Long usuarioId) {
        return usuarios.findById(usuarioId).map(u -> u.getUsuario()).orElse(null);
    }
}

package ec.coop.auth.acceso;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;

/** Escribe en la bitácora dentro de la transacción de quien llama. */
@Service
@RequiredArgsConstructor
public class RegistroAccesos {

    private final EventoAccesoRepository repo;
    private final Clock clock;

    public void registrar(TipoEvento tipo, String usuario, String actor, String ip, String detalle) {
        repo.save(new EventoAcceso(clock.instant(), tipo, usuario, actor, ip, detalle));
    }
}

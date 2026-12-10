package ec.coop.auth.acceso;

import java.time.Instant;

public record EventoAccesoResponse(Long id, Instant fecha, TipoEvento tipo, String usuario, String actor, String ip, String detalle) {

    public static EventoAccesoResponse de(EventoAcceso e) {
        return new EventoAccesoResponse(e.getId(), e.getFecha(), e.getTipo(), e.getUsuario(), e.getActor(), e.getIp(), e.getDetalle());
    }
}

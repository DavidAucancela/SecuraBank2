package ec.coop.auth.integracion;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** Reloj que los tests adelantan a mano. Solo avanza: los JWT emitidos siguen siendo válidos para el reloj real. */
public class RelojPrueba extends Clock {

    private volatile Instant ahora = Instant.now();

    public void avanzar(Duration d) { ahora = ahora.plus(d); }

    @Override public Instant instant() { return ahora; }
    @Override public ZoneId getZone() { return ZoneOffset.UTC; }
    @Override public Clock withZone(ZoneId zone) { return this; }
}

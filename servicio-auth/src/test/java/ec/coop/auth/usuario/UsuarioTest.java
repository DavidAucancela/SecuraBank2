package ec.coop.auth.usuario;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class UsuarioTest {

    private static final Instant T0 = Instant.parse("2026-12-10T15:00:00Z");
    private static final Duration QUINCE_MIN = Duration.ofMinutes(15);

    private Usuario nuevo() {
        return new Usuario("mlopez", "María López", null, Set.of(Rol.ASESOR), "{argon2}x", T0);
    }

    @Test
    void seBloqueaAlQuintoFalloYSeDesbloqueaSolo() {
        Usuario u = nuevo();
        for (int i = 1; i <= 4; i++) assertFalse(u.registrarFallo(T0, 5, QUINCE_MIN), "intento " + i);
        assertTrue(u.registrarFallo(T0, 5, QUINCE_MIN));
        assertTrue(u.bloqueado(T0.plusSeconds(60)));
        assertEquals(15, u.minutosDeBloqueo(T0));
        assertEquals(1, u.minutosDeBloqueo(T0.plusSeconds(14 * 60 + 30)), "redondea hacia arriba");
        assertFalse(u.bloqueado(T0.plus(QUINCE_MIN)));
    }

    @Test
    void unIngresoCorrectoReiniciaElContador() {
        Usuario u = nuevo();
        u.registrarFallo(T0, 5, QUINCE_MIN);
        u.registrarFallo(T0, 5, QUINCE_MIN);
        u.registrarAcceso(T0);
        assertEquals(0, u.getIntentosFallidos());
        for (int i = 1; i <= 4; i++) assertFalse(u.registrarFallo(T0, 5, QUINCE_MIN));
    }

    @Test
    void laContrasenaTemporalExigeCambioYLaPropiaNo() {
        Usuario u = nuevo();
        assertTrue(u.isDebeCambiarContrasena());
        u.cambiarContrasena("{argon2}y", T0);
        assertFalse(u.isDebeCambiarContrasena());
        u.registrarFallo(T0, 1, QUINCE_MIN);
        u.asignarContrasenaTemporal("{argon2}z", T0);
        assertTrue(u.isDebeCambiarContrasena());
        assertFalse(u.bloqueado(T0), "restablecer también desbloquea");
    }
}

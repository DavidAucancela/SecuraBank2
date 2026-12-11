package ec.coop.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;
import java.util.List;

/** Configuración de tokens, sesiones, bloqueo y clientes de servicio (prefijo {@code auth}). */
@ConfigurationProperties("auth")
public record AuthProperties(
        String emisor,
        String audiencia,
        Duration accesoTtl,
        Duration sesionTtl,
        Duration sistemaTtl,
        Duration graciaRenovacion,
        String clavePrivada,
        Cookie cookie,
        Bloqueo bloqueo,
        Admin admin,
        Invitado invitado,
        List<Cliente> clientes
) {
    public record Cookie(String nombre, String ruta, boolean segura) {}

    public record Bloqueo(int intentos, Duration duracion) {}

    public record Admin(String usuario, String nombre, String contrasenaInicial) {}

    /**
     * Acceso de solo lectura sin contraseña, para mostrar el sistema con datos de prueba. Apagado por defecto:
     * el invitado ve socios y créditos, así que solo se activa donde no hay datos reales.
     */
    public record Invitado(boolean habilitado, String usuario, Duration sesionTtl) {
        public Invitado {
            usuario = usuario == null || usuario.isBlank() ? "invitado" : usuario.trim().toLowerCase(java.util.Locale.ROOT);
            sesionTtl = sesionTtl == null ? Duration.ofMinutes(30) : sesionTtl;
        }
    }

    /** Al sobrescribir un elemento de la lista por propiedades se reemplaza entero: se exige id y roles. */
    public record Cliente(String id, String secreto, List<String> roles) {
        public Cliente {
            if (id == null || id.isBlank()) throw new IllegalArgumentException("auth.clientes: falta el id de un cliente");
            if (roles == null || roles.isEmpty()) throw new IllegalArgumentException("auth.clientes: el cliente " + id + " no tiene roles");
            roles = List.copyOf(roles);
        }
    }

    public AuthProperties {
        clientes = clientes == null ? List.of() : List.copyOf(clientes);
        invitado = invitado == null ? new Invitado(false, null, null) : invitado;
    }
}

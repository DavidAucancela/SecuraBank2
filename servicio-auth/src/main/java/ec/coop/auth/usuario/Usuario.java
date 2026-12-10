package ec.coop.auth.usuario;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;

@Entity
@Table(name = "usuario")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50, updatable = false)
    private String usuario;

    @Setter
    @Column(nullable = false, length = 120)
    private String nombre;

    @Setter
    @Column(length = 120)
    private String email;

    @Column(name = "contrasena_hash", nullable = false)
    private String contrasenaHash;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "usuario_rol", joinColumns = @JoinColumn(name = "usuario_id"))
    @Column(name = "rol", length = 20)
    @Enumerated(EnumType.STRING)
    private Set<Rol> roles = EnumSet.noneOf(Rol.class);

    @Setter
    @Column(nullable = false)
    private boolean activo = true;

    @Column(name = "debe_cambiar_contrasena", nullable = false)
    private boolean debeCambiarContrasena;

    @Column(name = "intentos_fallidos", nullable = false)
    private int intentosFallidos;

    @Column(name = "bloqueado_hasta")
    private Instant bloqueadoHasta;

    @Column(name = "ultimo_acceso")
    private Instant ultimoAcceso;

    @Column(name = "contrasena_cambiada_en")
    private Instant contrasenaCambiadaEn;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    /** Alta con contraseña temporal: debe cambiarla en el primer ingreso. */
    public Usuario(String usuario, String nombre, String email, Set<Rol> roles, String hashTemporal, Instant ahora) {
        this.usuario = usuario;
        this.nombre = nombre;
        this.email = email;
        asignarRoles(roles);
        this.contrasenaHash = hashTemporal;
        this.debeCambiarContrasena = true;
        this.creadoEn = ahora;
    }

    public void asignarRoles(Set<Rol> nuevos) {
        roles.clear();
        roles.addAll(nuevos);
    }

    public boolean esAdmin() { return roles.contains(Rol.ADMIN); }

    public boolean bloqueado(Instant ahora) {
        return bloqueadoHasta != null && bloqueadoHasta.isAfter(ahora);
    }

    /** Minutos que faltan para el desbloqueo, redondeado hacia arriba (mínimo 1). */
    public long minutosDeBloqueo(Instant ahora) {
        long segundos = Duration.between(ahora, bloqueadoHasta).toSeconds();
        return Math.max(1, (segundos + 59) / 60);
    }

    /**
     * Cuenta un intento fallido. Al llegar al máximo bloquea por la duración indicada y reinicia el contador.
     * @return true si este intento dejó la cuenta bloqueada
     */
    public boolean registrarFallo(Instant ahora, int maximo, Duration duracion) {
        intentosFallidos++;
        if (intentosFallidos >= maximo) {
            bloqueadoHasta = ahora.plus(duracion);
            intentosFallidos = 0;
            return true;
        }
        return false;
    }

    public void registrarAcceso(Instant ahora) {
        intentosFallidos = 0;
        bloqueadoHasta = null;
        ultimoAcceso = ahora;
    }

    public void desbloquear() {
        intentosFallidos = 0;
        bloqueadoHasta = null;
    }

    /** Contraseña elegida por el usuario. */
    public void cambiarContrasena(String hash, Instant ahora) {
        contrasenaHash = hash;
        debeCambiarContrasena = false;
        intentosFallidos = 0;
        contrasenaCambiadaEn = ahora;
    }

    /** Contraseña generada por un administrador: vuelve a exigir el cambio. */
    public void asignarContrasenaTemporal(String hash, Instant ahora) {
        contrasenaHash = hash;
        debeCambiarContrasena = true;
        contrasenaCambiadaEn = ahora;
        desbloquear();
    }

    /** Rehash transparente cuando cambian los parámetros de Argon2. */
    public void actualizarHash(String hash) {
        contrasenaHash = hash;
    }
}

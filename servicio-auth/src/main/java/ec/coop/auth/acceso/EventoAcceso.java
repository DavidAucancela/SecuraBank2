package ec.coop.auth.acceso;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** Entrada de la bitácora de accesos. Inmutable: solo se inserta. */
@Entity
@Table(name = "evento_acceso")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EventoAcceso {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private Instant fecha;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40, updatable = false)
    private TipoEvento tipo;

    /** A quién se refiere el evento (el usuario que ingresa o el usuario administrado). */
    @Column(length = 50, updatable = false)
    private String usuario;

    /** Quién lo provocó, si es otra persona (p. ej. el administrador que desbloquea). */
    @Column(length = 50, updatable = false)
    private String actor;

    @Column(length = 45, updatable = false)
    private String ip;

    @Column(length = 255, updatable = false)
    private String detalle;

    public EventoAcceso(Instant fecha, TipoEvento tipo, String usuario, String actor, String ip, String detalle) {
        this.fecha = fecha;
        this.tipo = tipo;
        this.usuario = recortar(usuario, 50);
        this.actor = recortar(actor, 50);
        this.ip = recortar(ip, 45);
        this.detalle = recortar(detalle, 255);
    }

    private static String recortar(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}

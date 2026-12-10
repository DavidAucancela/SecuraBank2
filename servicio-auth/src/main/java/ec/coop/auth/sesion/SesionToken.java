package ec.coop.auth.sesion;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

/** Token de renovación (solo su hash). Una familia es una sesión: comparte la fecha de expiración absoluta. */
@Entity
@Table(name = "sesion_token")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SesionToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false, updatable = false)
    private Long usuarioId;

    @Column(nullable = false, length = 36, updatable = false)
    private String familia;

    @Column(nullable = false, length = 64, unique = true, updatable = false)
    private String hash;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    @Column(name = "expira_en", nullable = false, updatable = false)
    private Instant expiraEn;

    @Column(name = "usado_en")
    private Instant usadoEn;

    @Column(name = "revocado_en")
    private Instant revocadoEn;

    @Column(length = 45, updatable = false)
    private String ip;

    @Column(length = 255, updatable = false)
    private String agente;

    public SesionToken(Long usuarioId, String familia, String hash, Instant creadoEn, Instant expiraEn, String ip, String agente) {
        this.usuarioId = usuarioId;
        this.familia = familia;
        this.hash = hash;
        this.creadoEn = creadoEn;
        this.expiraEn = expiraEn;
        this.ip = ip;
        this.agente = agente;
    }

    public boolean vigente(Instant ahora) {
        return revocadoEn == null && expiraEn.isAfter(ahora);
    }

    public void marcarUsado(Instant ahora) {
        if (usadoEn == null) usadoEn = ahora;
    }
}

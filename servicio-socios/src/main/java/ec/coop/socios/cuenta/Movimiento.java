package ec.coop.socios.cuenta;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.annotation.LastModifiedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "movimiento")
@Getter
@Setter
@NoArgsConstructor
public class Movimiento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuenta_id", nullable = false, updatable = false)
    private CuentaAhorro cuenta;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30, updatable = false)
    private TipoMovimiento tipo;

    @Column(nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal monto;

    @Column(name = "saldo_resultante", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal saldoResultante;

    /** Clave de idempotencia: la misma transacción nunca se aplica dos veces. */
    @Column(name = "transaccion_id", nullable = false, unique = true, length = 64, updatable = false)
    private String transaccionId;

    @Column(length = 255)
    private String descripcion;

    @Column(nullable = false)
    private boolean reversado;

    @Column(nullable = false, updatable = false)
    private Instant fecha;

    /** Quién hizo la operación; en los movimientos de créditos, la persona a nombre de quien actuó el servicio. */
    @CreatedBy
    @Column(name = "registrado_por", length = 50, updatable = false)
    private String registradoPor;
}

package ec.coop.socios.cuenta;

import ec.coop.socios.common.ReglaNegocioException;
import ec.coop.socios.socio.Socio;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedBy;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@EntityListeners(AuditingEntityListener.class)
@Table(name = "cuenta_ahorro")
@Getter
@Setter
@NoArgsConstructor
public class CuentaAhorro {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "numero_cuenta", unique = true, length = 10)
    private String numeroCuenta;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "socio_id", nullable = false, updatable = false)
    private Socio socio;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal saldo = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoCuenta estado;

    @Column(name = "fecha_apertura", nullable = false, updatable = false)
    private LocalDate fechaApertura;

    /** Aplica el movimiento al saldo. Las reglas viven en la entidad, no en el controlador. */
    public BigDecimal aplicar(TipoMovimiento tipo, BigDecimal monto) {
        if (estado != EstadoCuenta.ACTIVA) {
            throw new ReglaNegocioException("La cuenta " + numeroCuenta + " no está activa");
        }
        if (monto == null || monto.signum() <= 0) {
            throw new ReglaNegocioException("El monto debe ser mayor a cero");
        }
        BigDecimal nuevo = tipo.suma() ? saldo.add(monto) : saldo.subtract(monto);
        if (nuevo.signum() < 0) {
            throw new ReglaNegocioException("Saldo insuficiente en la cuenta " + numeroCuenta);
        }
        saldo = nuevo;
        return saldo;
    }

    /** Quién abrió la cuenta (auditoría de JPA). */
    @CreatedBy
    @Column(name = "abierta_por", length = 50, updatable = false)
    private String abiertaPor;
}

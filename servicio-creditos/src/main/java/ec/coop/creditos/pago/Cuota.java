package ec.coop.creditos.pago;

import ec.coop.creditos.amortizacion.CuotaProyectada;
import ec.coop.creditos.common.ReglaNegocioException;
import ec.coop.creditos.credito.Credito;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "cuota")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Cuota {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "credito_id", nullable = false, updatable = false)
    private Credito credito;

    @Column(nullable = false, updatable = false)
    private int numero;

    @Column(name = "fecha_vencimiento", nullable = false, updatable = false)
    private LocalDate fechaVencimiento;

    @Column(nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal capital;

    @Column(nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal interes;

    @Column(nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal total;

    @Column(name = "saldo_capital", nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal saldoCapital;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoCuota estado;

    @Column(name = "fecha_pago")
    private Instant fechaPago;

    public Cuota(Credito credito, CuotaProyectada p) {
        this.credito = credito;
        this.numero = p.numero();
        this.fechaVencimiento = p.fechaVencimiento();
        this.capital = p.capital();
        this.interes = p.interes();
        this.total = p.total();
        this.saldoCapital = p.saldoCapital();
        this.estado = EstadoCuota.PENDIENTE;
    }

    public void marcarPagada(Instant fecha) {
        if (estado == EstadoCuota.PAGADA) {
            throw new ReglaNegocioException("La cuota " + numero + " ya está pagada");
        }
        estado = EstadoCuota.PAGADA;
        fechaPago = fecha;
    }
}

package ec.coop.creditos.credito;

import ec.coop.creditos.amortizacion.MetodoAmortizacion;
import ec.coop.creditos.common.ReglaNegocioException;
import ec.coop.creditos.producto.ProductoCredito;
import ec.coop.creditos.reglas.ResultadoRegla;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "credito")
@Getter
@Setter
@NoArgsConstructor
public class Credito {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "socio_id", nullable = false, updatable = false)
    private Long socioId;

    @Column(name = "cuenta_id", nullable = false, updatable = false)
    private Long cuentaId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "producto_id", nullable = false, updatable = false)
    private ProductoCredito producto;

    @Column(nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal monto;

    @Column(name = "tasa_anual", nullable = false, precision = 7, scale = 4, updatable = false)
    private BigDecimal tasaAnual;

    @Column(name = "plazo_meses", nullable = false, updatable = false)
    private int plazoMeses;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    private MetodoAmortizacion metodo;

    @Column(name = "cuota_maxima", nullable = false, precision = 14, scale = 2)
    private BigDecimal cuotaMaxima;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Setter(lombok.AccessLevel.NONE)
    private EstadoCredito estado = EstadoCredito.SOLICITADO;

    @Column(name = "motivo_rechazo")
    private String motivoRechazo;

    @Column(name = "fecha_solicitud", nullable = false, updatable = false)
    private Instant fechaSolicitud;

    @Column(name = "fecha_resolucion")
    private Instant fechaResolucion;

    @Column(name = "fecha_desembolso")
    private java.time.LocalDate fechaDesembolso;

    /** Quién solicitó, resolvió (aprobó o rechazó) y desembolsó: el registro de «cuatro ojos». */
    @Column(name = "solicitado_por", length = 50, updatable = false)
    private String solicitadoPor;

    @Column(name = "resuelto_por", length = 50)
    private String resueltoPor;

    @Column(name = "desembolsado_por", length = 50)
    private String desembolsadoPor;

    /** Bloqueo optimista: si dos asesores resuelven el mismo crédito a la vez, uno recibe 409. */
    @Version
    private long version;

    @ElementCollection
    @CollectionTable(name = "credito_evaluacion", joinColumns = @JoinColumn(name = "credito_id"))
    @OrderColumn(name = "orden")
    private List<EvaluacionRegla> evaluacion = new ArrayList<>();

    /** Única forma de cambiar de estado: valida la transición contra la máquina de estados. */
    public void transicionar(EstadoCredito destino) {
        if (!estado.puedePasarA(destino)) {
            throw new ReglaNegocioException(
                    "No se puede pasar el crédito de " + estado + " a " + destino);
        }
        estado = destino;
    }

    public void registrarEvaluacion(List<ResultadoRegla> resultados) {
        evaluacion.clear();
        resultados.forEach(r -> evaluacion.add(new EvaluacionRegla(r)));
    }
}

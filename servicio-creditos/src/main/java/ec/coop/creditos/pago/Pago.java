package ec.coop.creditos.pago;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "pago")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Pago {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "credito_id", nullable = false, updatable = false)
    private Long creditoId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cuota_id", nullable = false, updatable = false)
    private Cuota cuota;

    /** Id que envía el cliente; también deriva los ids de los movimientos en cuentas. */
    @Column(name = "transaccion_id", nullable = false, unique = true, length = 50, updatable = false)
    private String transaccionId;

    @Column(nullable = false, precision = 14, scale = 2, updatable = false)
    private BigDecimal monto;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private EstadoPago estado;

    @Column(length = 255)
    private String detalle;

    /** Quién pidió el cobro; vacío si lo originó el sistema. */
    @Column(name = "registrado_por", length = 50, updatable = false)
    private String registradoPor;

    @Column(name = "creado_en", nullable = false, updatable = false)
    private Instant creadoEn;

    @Column(name = "actualizado_en", nullable = false)
    private Instant actualizadoEn;

    public Pago(Long creditoId, Cuota cuota, String transaccionId, Instant ahora) {
        this.creditoId = creditoId;
        this.cuota = cuota;
        this.transaccionId = transaccionId;
        this.monto = cuota.getTotal();
        this.estado = EstadoPago.PENDIENTE;
        this.registradoPor = ec.coop.creditos.seguridad.Actor.actual().orElse(null);
        this.creadoEn = ahora;
        this.actualizadoEn = ahora;
    }

    /** Id del débito en el servicio de cuentas: determinístico, así los reintentos no duplican. */
    public String transaccionDebito() {
        return "CRED-PAGO-" + transaccionId;
    }

    public String transaccionReverso() {
        return "REV-" + transaccionDebito();
    }

    public void cambiarEstado(EstadoPago nuevo, String detalle, Instant ahora) {
        this.estado = nuevo;
        this.detalle = detalle == null || detalle.length() <= 255 ? detalle : detalle.substring(0, 255);
        this.actualizadoEn = ahora;
    }
}

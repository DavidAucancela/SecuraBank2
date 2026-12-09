package ec.coop.creditos.producto;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "producto_credito")
@Getter
@Setter
@NoArgsConstructor
public class ProductoCredito {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 30)
    private String codigo;

    @Column(nullable = false, length = 100)
    private String nombre;

    /** Tasa nominal anual en porcentaje (16.77 = 16,77 %). */
    @Column(name = "tasa_anual", nullable = false, precision = 7, scale = 4)
    private BigDecimal tasaAnual;

    @Column(name = "monto_minimo", nullable = false, precision = 14, scale = 2)
    private BigDecimal montoMinimo;

    @Column(name = "monto_maximo", nullable = false, precision = 14, scale = 2)
    private BigDecimal montoMaximo;

    @Column(name = "plazo_minimo", nullable = false)
    private int plazoMinimo;

    @Column(name = "plazo_maximo", nullable = false)
    private int plazoMaximo;

    @Column(nullable = false)
    private boolean activo;
}

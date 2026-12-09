package ec.coop.creditos.amortizacion;

import java.math.BigDecimal;
import java.util.List;

public record TablaAmortizacion(MetodoAmortizacion metodo, BigDecimal monto, BigDecimal tasaAnual,
                                int plazoMeses, List<CuotaProyectada> cuotas) {

    public BigDecimal totalInteres() {
        return cuotas.stream().map(CuotaProyectada::interes).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal totalPagar() {
        return cuotas.stream().map(CuotaProyectada::total).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** La cuota más alta: la que se compara contra los ingresos del socio. */
    public BigDecimal cuotaMaxima() {
        return cuotas.stream().map(CuotaProyectada::total).max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
    }
}

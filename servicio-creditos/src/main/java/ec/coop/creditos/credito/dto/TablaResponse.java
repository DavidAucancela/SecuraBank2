package ec.coop.creditos.credito.dto;

import ec.coop.creditos.amortizacion.CuotaProyectada;
import ec.coop.creditos.amortizacion.MetodoAmortizacion;
import ec.coop.creditos.amortizacion.TablaAmortizacion;

import java.math.BigDecimal;
import java.util.List;

public record TablaResponse(MetodoAmortizacion metodo, BigDecimal monto, BigDecimal tasaAnual, int plazoMeses,
                            BigDecimal cuotaMaxima, BigDecimal totalInteres, BigDecimal totalPagar,
                            List<CuotaProyectada> cuotas) {
    public static TablaResponse de(TablaAmortizacion t) {
        return new TablaResponse(t.metodo(), t.monto(), t.tasaAnual(), t.plazoMeses(),
                t.cuotaMaxima(), t.totalInteres(), t.totalPagar(), t.cuotas());
    }
}

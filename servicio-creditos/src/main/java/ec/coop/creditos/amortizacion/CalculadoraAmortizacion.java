package ec.coop.creditos.amortizacion;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Calcula la tabla de amortización con cuotas mensuales.
 * Los cálculos intermedios usan 34 dígitos (DECIMAL128) y cada valor de la tabla se redondea
 * a centavos (HALF_UP). La última cuota absorbe la diferencia de redondeo para que la suma
 * del capital sea exactamente el monto prestado y el saldo final quede en cero.
 */
@Component
public class CalculadoraAmortizacion {

    private static final MathContext MC = MathContext.DECIMAL128;
    private static final BigDecimal CIEN = BigDecimal.valueOf(100);
    private static final BigDecimal DOCE = BigDecimal.valueOf(12);

    public TablaAmortizacion calcular(MetodoAmortizacion metodo, BigDecimal monto, BigDecimal tasaAnual,
                                      int plazoMeses, LocalDate fechaInicio) {
        if (monto == null || monto.signum() <= 0) throw new IllegalArgumentException("monto debe ser > 0");
        if (tasaAnual == null || tasaAnual.signum() < 0) throw new IllegalArgumentException("tasa debe ser >= 0");
        if (plazoMeses <= 0) throw new IllegalArgumentException("plazo debe ser > 0");

        BigDecimal capitalTotal = centavos(monto);
        BigDecimal tasaMensual = tasaAnual.divide(CIEN, MC).divide(DOCE, MC);

        List<CuotaProyectada> cuotas = switch (metodo) {
            case FRANCES -> frances(capitalTotal, tasaMensual, plazoMeses, fechaInicio);
            case ALEMAN -> aleman(capitalTotal, tasaMensual, plazoMeses, fechaInicio);
        };
        return new TablaAmortizacion(metodo, capitalTotal, tasaAnual, plazoMeses, List.copyOf(cuotas));
    }

    /** Cuota fija: C = P · i / (1 − (1 + i)^−n). Con tasa 0, C = P / n. */
    private List<CuotaProyectada> frances(BigDecimal p, BigDecimal i, int n, LocalDate inicio) {
        BigDecimal cuotaFija;
        if (i.signum() == 0) {
            cuotaFija = centavos(p.divide(BigDecimal.valueOf(n), MC));
        } else {
            BigDecimal factor = BigDecimal.ONE.add(i).pow(n, MC);              // (1+i)^n
            cuotaFija = centavos(p.multiply(i, MC).multiply(factor, MC)
                    .divide(factor.subtract(BigDecimal.ONE), MC));             // P·i·(1+i)^n / ((1+i)^n − 1)
        }

        List<CuotaProyectada> cuotas = new ArrayList<>(n);
        BigDecimal saldo = p;
        for (int k = 1; k <= n; k++) {
            BigDecimal interes = centavos(saldo.multiply(i, MC));
            BigDecimal capital = (k == n) ? saldo : cuotaFija.subtract(interes);
            saldo = saldo.subtract(capital);
            cuotas.add(new CuotaProyectada(k, inicio.plusMonths(k), capital, interes,
                    capital.add(interes), saldo));
        }
        return cuotas;
    }

    /** Capital fijo P / n; el interés se calcula sobre el saldo, por eso la cuota decrece. */
    private List<CuotaProyectada> aleman(BigDecimal p, BigDecimal i, int n, LocalDate inicio) {
        BigDecimal capitalFijo = centavos(p.divide(BigDecimal.valueOf(n), MC));

        List<CuotaProyectada> cuotas = new ArrayList<>(n);
        BigDecimal saldo = p;
        for (int k = 1; k <= n; k++) {
            BigDecimal interes = centavos(saldo.multiply(i, MC));
            BigDecimal capital = (k == n) ? saldo : capitalFijo;
            saldo = saldo.subtract(capital);
            cuotas.add(new CuotaProyectada(k, inicio.plusMonths(k), capital, interes,
                    capital.add(interes), saldo));
        }
        return cuotas;
    }

    private static BigDecimal centavos(BigDecimal v) {
        return v.setScale(2, RoundingMode.HALF_UP);
    }
}

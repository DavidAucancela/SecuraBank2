package ec.coop.creditos.amortizacion;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class CalculadoraAmortizacionTest {

    private final CalculadoraAmortizacion calc = new CalculadoraAmortizacion();
    private static final LocalDate INICIO = LocalDate.of(2026, 1, 15);

    private static BigDecimal bd(String v) { return new BigDecimal(v); }

    @Test
    void francesCuotaFijaConocida() {
        // 10 000 al 12 % anual (1 % mensual) en 12 meses: cuota 888,49 (valor de referencia financiero)
        var t = calc.calcular(MetodoAmortizacion.FRANCES, bd("10000"), bd("12"), 12, INICIO);

        assertEquals(12, t.cuotas().size());
        var primera = t.cuotas().getFirst();
        assertEquals(bd("888.49"), primera.total());
        assertEquals(bd("100.00"), primera.interes());
        assertEquals(bd("788.49"), primera.capital());
        // todas las cuotas salvo la última son idénticas
        t.cuotas().subList(0, 11).forEach(c -> assertEquals(bd("888.49"), c.total()));
    }

    @Test
    void alemanCapitalFijoYCuotaDecreciente() {
        // 12 000 al 12 % en 12 meses: capital 1 000/mes, interés 120 → 10
        var t = calc.calcular(MetodoAmortizacion.ALEMAN, bd("12000"), bd("12"), 12, INICIO);

        var primera = t.cuotas().getFirst();
        var ultima = t.cuotas().getLast();
        assertEquals(bd("1000.00"), primera.capital());
        assertEquals(bd("120.00"), primera.interes());
        assertEquals(bd("1120.00"), primera.total());
        assertEquals(bd("1010.00"), ultima.total());
        assertEquals(bd("780.00"), t.totalInteres());   // 12 000 · 1 % · (12+11+…+1) / 12
        for (int k = 1; k < t.cuotas().size(); k++) {
            assertTrue(t.cuotas().get(k).total().compareTo(t.cuotas().get(k - 1).total()) < 0);
        }
        assertEquals(primera.total(), t.cuotaMaxima());
    }

    @ParameterizedTest(name = "{0} {1} al {2}% en {3} meses")
    @CsvSource({
            "FRANCES, 10000, 12, 12",
            "FRANCES, 1000, 16.77, 7",
            "FRANCES, 3333.33, 28.5, 36",
            "ALEMAN, 1000, 16.77, 7",
            "ALEMAN, 3333.33, 28.5, 36",
            "ALEMAN, 100, 0, 3",
            "FRANCES, 100, 0, 3"
    })
    void elCapitalSumaExactamenteElMontoYElSaldoTerminaEnCero(MetodoAmortizacion m, String monto, String tasa, int n) {
        var t = calc.calcular(m, bd(monto), bd(tasa), n, INICIO);

        BigDecimal sumaCapital = t.cuotas().stream().map(CuotaProyectada::capital)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        assertEquals(0, sumaCapital.compareTo(bd(monto)), "capital total");
        assertEquals(0, t.cuotas().getLast().saldoCapital().signum(), "saldo final");
        t.cuotas().forEach(c -> {
            assertEquals(c.capital().add(c.interes()), c.total());
            assertTrue(c.capital().signum() >= 0);
        });
    }

    @Test
    void alemanPagaMenosInteresQueFrances() {
        var fr = calc.calcular(MetodoAmortizacion.FRANCES, bd("5000"), bd("16.77"), 24, INICIO);
        var al = calc.calcular(MetodoAmortizacion.ALEMAN, bd("5000"), bd("16.77"), 24, INICIO);
        assertTrue(al.totalInteres().compareTo(fr.totalInteres()) < 0);
    }

    @Test
    void tasaCeroNoCobraInteres() {
        var t = calc.calcular(MetodoAmortizacion.FRANCES, bd("100"), BigDecimal.ZERO, 3, INICIO);
        assertEquals(0, t.totalInteres().signum());
        assertEquals(bd("33.33"), t.cuotas().getFirst().total());
        assertEquals(bd("33.34"), t.cuotas().getLast().total());
    }

    @Test
    void vencimientosMensualesDesdeLaFechaDeInicio() {
        var t = calc.calcular(MetodoAmortizacion.FRANCES, bd("1000"), bd("12"), 3, LocalDate.of(2026, 1, 31));
        assertEquals(LocalDate.of(2026, 2, 28), t.cuotas().get(0).fechaVencimiento());
        assertEquals(LocalDate.of(2026, 3, 31), t.cuotas().get(1).fechaVencimiento());
        assertEquals(LocalDate.of(2026, 4, 30), t.cuotas().get(2).fechaVencimiento());
    }

    @Test
    void datosInvalidosLanzanExcepcion() {
        assertThrows(IllegalArgumentException.class,
                () -> calc.calcular(MetodoAmortizacion.FRANCES, BigDecimal.ZERO, bd("12"), 12, INICIO));
        assertThrows(IllegalArgumentException.class,
                () -> calc.calcular(MetodoAmortizacion.FRANCES, bd("100"), bd("-1"), 12, INICIO));
        assertThrows(IllegalArgumentException.class,
                () -> calc.calcular(MetodoAmortizacion.ALEMAN, bd("100"), bd("12"), 0, INICIO));
    }
}

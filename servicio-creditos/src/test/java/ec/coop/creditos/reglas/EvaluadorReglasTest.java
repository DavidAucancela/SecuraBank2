package ec.coop.creditos.reglas;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EvaluadorReglasTest {

    // Hoy = 2026-12-08; reglas: 3 meses, 10 % de encaje, cuota ≤ 40 % de ingresos
    private final EvaluadorReglas evaluador = new EvaluadorReglas(
            new ReglasCreditoProperties(3, new BigDecimal("10"), new BigDecimal("40")),
            Clock.fixed(Instant.parse("2026-12-08T12:00:00Z"), ZoneOffset.UTC));

    private static BigDecimal bd(String v) { return new BigDecimal(v); }

    /** Socio que cumple todo: 6 meses, saldo 600 para 5 000 (encaje 500), cuota 300 con ingresos 1 000 (máx 400). */
    private DatosEvaluacion ok() {
        return new DatosEvaluacion(true, LocalDate.of(2026, 6, 8), bd("1000"), true,
                bd("600"), bd("5000"), bd("300"));
    }

    private ResultadoRegla regla(List<ResultadoRegla> rs, Regla r) {
        return rs.stream().filter(x -> x.regla() == r).findFirst().orElseThrow();
    }

    @Test
    void socioQueCumpleTodoPasaTodasLasReglas() {
        var rs = evaluador.evaluar(ok());
        assertEquals(5, rs.size());
        assertTrue(EvaluadorReglas.todasCumplen(rs));
    }

    @Test
    void antiguedadJustoEnElLimiteCumple() {
        var d = new DatosEvaluacion(true, LocalDate.of(2026, 9, 8), bd("1000"), true, bd("600"), bd("5000"), bd("300"));
        assertTrue(regla(evaluador.evaluar(d), Regla.ANTIGUEDAD_MINIMA).cumple());
    }

    @Test
    void antiguedadUnDiaMenorNoCumple() {
        var d = new DatosEvaluacion(true, LocalDate.of(2026, 9, 9), bd("1000"), true, bd("600"), bd("5000"), bd("300"));
        var r = regla(evaluador.evaluar(d), Regla.ANTIGUEDAD_MINIMA);
        assertFalse(r.cumple());
        assertTrue(r.detalle().contains("2 meses"));
    }

    @Test
    void encajeExactoCumpleYUnCentavoMenosNo() {
        var exacto = new DatosEvaluacion(true, LocalDate.of(2026, 1, 1), bd("1000"), true, bd("500.00"), bd("5000"), bd("300"));
        var falta = new DatosEvaluacion(true, LocalDate.of(2026, 1, 1), bd("1000"), true, bd("499.99"), bd("5000"), bd("300"));
        assertTrue(regla(evaluador.evaluar(exacto), Regla.ENCAJE).cumple());
        assertFalse(regla(evaluador.evaluar(falta), Regla.ENCAJE).cumple());
    }

    @Test
    void cuotaMayorAlPorcentajeDeIngresosNoCumple() {
        var d = new DatosEvaluacion(true, LocalDate.of(2026, 1, 1), bd("1000"), true, bd("600"), bd("5000"), bd("400.01"));
        assertFalse(regla(evaluador.evaluar(d), Regla.CAPACIDAD_PAGO).cumple());
    }

    @Test
    void sinIngresosNoHayCapacidadDePago() {
        var d = new DatosEvaluacion(true, LocalDate.of(2026, 1, 1), BigDecimal.ZERO, true, bd("600"), bd("5000"), bd("1"));
        assertFalse(regla(evaluador.evaluar(d), Regla.CAPACIDAD_PAGO).cumple());
    }

    @Test
    void evaluaTodasLasReglasAunqueVariasFallen() {
        var d = new DatosEvaluacion(false, LocalDate.of(2026, 12, 1), bd("100"), false, BigDecimal.ZERO, bd("5000"), bd("300"));
        var rs = evaluador.evaluar(d);
        assertEquals(5, rs.size());
        assertTrue(rs.stream().noneMatch(ResultadoRegla::cumple));
    }

    @Test
    void losPorcentajesSalenDeLaConfiguracion() {
        var estricto = new EvaluadorReglas(
                new ReglasCreditoProperties(12, new BigDecimal("20"), new BigDecimal("30")),
                Clock.fixed(Instant.parse("2026-12-08T12:00:00Z"), ZoneOffset.UTC));
        var rs = estricto.evaluar(ok());
        assertFalse(regla(rs, Regla.ANTIGUEDAD_MINIMA).cumple());   // 6 < 12
        assertFalse(regla(rs, Regla.ENCAJE).cumple());              // 600 < 1 000
        assertTrue(regla(rs, Regla.CAPACIDAD_PAGO).cumple());       // cuota 300 = máx 30 % de 1 000
    }
}

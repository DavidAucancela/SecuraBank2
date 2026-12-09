package ec.coop.creditos.reglas;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Motor de reglas puro: no llama a otros servicios ni a la base de datos,
 * por eso se prueba con tests unitarios simples. Evalúa todas las reglas
 * (no se detiene en la primera) para que el asesor vea el panorama completo.
 */
@Component
@RequiredArgsConstructor
public class EvaluadorReglas {

    private static final BigDecimal CIEN = BigDecimal.valueOf(100);

    private final ReglasCreditoProperties config;
    private final Clock clock;

    public List<ResultadoRegla> evaluar(DatosEvaluacion d) {
        return List.of(socioActivo(d), cuentaValida(d), antiguedad(d), encaje(d), capacidadPago(d));
    }

    public static boolean todasCumplen(List<ResultadoRegla> resultados) {
        return resultados.stream().allMatch(ResultadoRegla::cumple);
    }

    private ResultadoRegla socioActivo(DatosEvaluacion d) {
        return new ResultadoRegla(Regla.SOCIO_ACTIVO, d.socioActivo(),
                d.socioActivo() ? "El socio está activo" : "El socio no está activo");
    }

    private ResultadoRegla cuentaValida(DatosEvaluacion d) {
        return new ResultadoRegla(Regla.CUENTA_VALIDA, d.cuentaActivaDelSocio(),
                d.cuentaActivaDelSocio() ? "Cuenta de ahorro activa del socio"
                        : "La cuenta no está activa o no pertenece al socio");
    }

    private ResultadoRegla antiguedad(DatosEvaluacion d) {
        long meses = ChronoUnit.MONTHS.between(d.fechaIngresoSocio(), LocalDate.now(clock));
        int minimo = config.antiguedadMinimaMeses();
        return new ResultadoRegla(Regla.ANTIGUEDAD_MINIMA, meses >= minimo,
                "Antigüedad %d meses (mínimo %d)".formatted(meses, minimo));
    }

    private ResultadoRegla encaje(DatosEvaluacion d) {
        BigDecimal requerido = porcentaje(d.montoSolicitado(), config.porcentajeEncaje());
        boolean cumple = d.saldoCuenta().compareTo(requerido) >= 0;
        return new ResultadoRegla(Regla.ENCAJE, cumple,
                "Saldo %s, encaje requerido %s (%s %% del monto)"
                        .formatted(d.saldoCuenta(), requerido, config.porcentajeEncaje().stripTrailingZeros().toPlainString()));
    }

    private ResultadoRegla capacidadPago(DatosEvaluacion d) {
        BigDecimal maximo = porcentaje(d.ingresosMensuales(), config.porcentajeMaximoCuotaIngresos());
        boolean cumple = d.cuotaMaxima().compareTo(maximo) <= 0;
        return new ResultadoRegla(Regla.CAPACIDAD_PAGO, cumple,
                "Cuota %s, máximo permitido %s (%s %% de ingresos %s)"
                        .formatted(d.cuotaMaxima(), maximo,
                                config.porcentajeMaximoCuotaIngresos().stripTrailingZeros().toPlainString(),
                                d.ingresosMensuales()));
    }

    private static BigDecimal porcentaje(BigDecimal base, BigDecimal pct) {
        return base.multiply(pct).divide(CIEN, 2, RoundingMode.HALF_UP);
    }
}

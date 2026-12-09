package ec.coop.creditos.reglas;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Lo que el motor de reglas necesita saber del socio, su cuenta y la solicitud. */
public record DatosEvaluacion(
        boolean socioActivo,
        LocalDate fechaIngresoSocio,
        BigDecimal ingresosMensuales,
        boolean cuentaActivaDelSocio,
        BigDecimal saldoCuenta,
        BigDecimal montoSolicitado,
        BigDecimal cuotaMaxima
) {}

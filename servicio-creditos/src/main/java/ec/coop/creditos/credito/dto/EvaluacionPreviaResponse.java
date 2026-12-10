package ec.coop.creditos.credito.dto;

import ec.coop.creditos.reglas.ResultadoRegla;

import java.math.BigDecimal;
import java.util.List;

/** Resultado de evaluar una solicitud sin registrarla. */
public record EvaluacionPreviaResponse(boolean cumpleReglas, List<ResultadoRegla> evaluacion, BigDecimal cuotaMaxima) {}

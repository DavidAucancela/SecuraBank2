package ec.coop.creditos.credito.dto;

import ec.coop.creditos.credito.EstadoCredito;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Indicadores del inicio.
 *
 * @param carteraVigente   suma de los montos desembolsados que siguen vigentes
 * @param montoPorDecidir  suma de las solicitudes que esperan aprobación
 * @param pagosPendientes  cobros atascados que el reconciliador todavía no resolvió
 */
public record ResumenCreditosResponse(Map<EstadoCredito, Long> porEstado, BigDecimal carteraVigente,
                                      BigDecimal montoPorDecidir, long pagosPendientes) {}

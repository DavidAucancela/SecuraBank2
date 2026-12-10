package ec.coop.creditos.credito.dto;

import ec.coop.creditos.amortizacion.MetodoAmortizacion;
import ec.coop.creditos.credito.Credito;
import ec.coop.creditos.credito.EstadoCredito;
import ec.coop.creditos.reglas.ResultadoRegla;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CreditoResponse(
        Long id, Long socioId, Long cuentaId, String producto, BigDecimal monto, BigDecimal tasaAnual,
        int plazoMeses, MetodoAmortizacion metodo, BigDecimal cuotaMaxima, EstadoCredito estado,
        boolean cumpleReglas, List<ResultadoRegla> evaluacion, String motivoRechazo,
        Instant fechaSolicitud, Instant fechaResolucion, java.time.LocalDate fechaDesembolso,
        String solicitadoPor, String resueltoPor, String desembolsadoPor
) {
    public static CreditoResponse de(Credito c) {
        List<ResultadoRegla> ev = c.getEvaluacion().stream()
                .map(e -> new ResultadoRegla(e.getRegla(), e.isCumple(), e.getDetalle())).toList();
        return new CreditoResponse(c.getId(), c.getSocioId(), c.getCuentaId(), c.getProducto().getCodigo(),
                c.getMonto(), c.getTasaAnual(), c.getPlazoMeses(), c.getMetodo(), c.getCuotaMaxima(),
                c.getEstado(), ev.stream().allMatch(ResultadoRegla::cumple), ev, c.getMotivoRechazo(),
                c.getFechaSolicitud(), c.getFechaResolucion(), c.getFechaDesembolso(),
                c.getSolicitadoPor(), c.getResueltoPor(), c.getDesembolsadoPor());
    }
}

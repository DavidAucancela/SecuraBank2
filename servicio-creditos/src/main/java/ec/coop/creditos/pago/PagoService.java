package ec.coop.creditos.pago;

import ec.coop.creditos.common.ConflictoException;
import ec.coop.creditos.common.RecursoNoEncontradoException;
import ec.coop.creditos.common.ReglaNegocioException;
import ec.coop.creditos.common.ServicioNoDisponibleException;
import ec.coop.creditos.credito.Credito;
import ec.coop.creditos.credito.CreditoRepository;
import ec.coop.creditos.credito.EstadoCredito;
import ec.coop.creditos.pago.dto.CuotaResponse;
import ec.coop.creditos.pago.dto.PagoResponse;
import ec.coop.creditos.socios.SociosClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Pago de cuotas como saga orquestada entre dos servicios con bases de datos distintas.
 *
 *   1. [local]  registrar el pago PENDIENTE                (bloquea el crédito: un pago a la vez)
 *   2. [remoto] debitar la cuenta con id determinístico    (idempotente: reintentar es seguro)
 *   3. [local]  confirmar: cuota PAGADA, pago CONFIRMADO, y crédito CANCELADO si era la última
 *
 * Fallos:
 *   - 2 rechazado (saldo insuficiente) → pago FALLIDO, no se movió dinero.
 *   - 2 sin respuesta (timeout/caída)  → queda PENDIENTE; el reintento o el reconciliador lo retoma.
 *   - 3 falla por error técnico        → queda PENDIENTE; recuperación hacia adelante con el reconciliador.
 *   - 3 falla por regla de negocio     → compensación: se reversa el débito y el pago queda REVERSADO.
 *
 * No se usa una transacción distribuida (2PC): cada paso es una transacción local corta.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PagoService {

    private final CreditoRepository creditos;
    private final CuotaRepository cuotas;
    private final PagoRepository pagos;
    private final SociosClient socios;
    private final TransactionTemplate tx;
    private final Clock clock;

    public PagoResponse pagarSiguienteCuota(Long creditoId, String transaccionId) {
        Pago pago = tx.execute(s -> registrar(creditoId, transaccionId));
        return switch (pago.getEstado()) {
            case PENDIENTE -> ejecutar(pago.getId());
            case CONFIRMADO, REVERSADO -> PagoResponse.de(pago);   // reintento de algo ya resuelto
            case FALLIDO -> throw new ReglaNegocioException(
                    "El pago " + transaccionId + " falló: " + pago.getDetalle() + ". Use un transaccionId nuevo");
        };
    }

    /** Pasos 2 y 3. También lo invoca el reconciliador para los pagos que quedaron PENDIENTES. */
    public PagoResponse ejecutar(Long pagoId) {
        Pago pago = tx.execute(s -> cargar(pagoId));
        if (pago.getEstado() != EstadoPago.PENDIENTE) return PagoResponse.de(pago);
        Long cuentaId = tx.execute(s -> creditos.findById(pago.getCreditoId()).orElseThrow().getCuentaId());

        try {
            socios.debitarPago(cuentaId, pago.transaccionDebito(), pago.getMonto(),
                    "Pago cuota " + pago.getCuota().getNumero() + " crédito " + pago.getCreditoId());
        } catch (ReglaNegocioException | ConflictoException | RecursoNoEncontradoException e) {
            // Rechazo definitivo del servicio de cuentas: no se debitó nada.
            tx.executeWithoutResult(s -> cargar(pagoId).cambiarEstado(EstadoPago.FALLIDO, e.getMessage(), ahora()));
            throw e;
        } // ServicioNoDisponibleException se propaga: el pago queda PENDIENTE (resultado incierto)

        try {
            return tx.execute(s -> confirmar(pagoId));
        } catch (ReglaNegocioException e) {
            compensar(pagoId, cuentaId, e.getMessage());
            throw e;
        }
    }

    public List<CuotaResponse> cuotas(Long creditoId) {
        return tx.execute(s -> cuotas.findByCreditoIdOrderByNumeroAsc(creditoId).stream().map(CuotaResponse::de).toList());
    }

    public List<PagoResponse> pagos(Long creditoId) {
        return tx.execute(s -> pagos.findByCreditoIdOrderByIdDesc(creditoId).stream().map(PagoResponse::de).toList());
    }

    // ---------- pasos locales ----------

    private Pago registrar(Long creditoId, String transaccionId) {
        var previo = pagos.findByTransaccionId(transaccionId);
        if (previo.isPresent()) {
            Pago p = previo.get();
            if (!p.getCreditoId().equals(creditoId)) {
                throw new ConflictoException("transaccionId " + transaccionId + " ya se usó en otro crédito");
            }
            p.getCuota().getNumero();   // inicializa el proxy dentro de la transacción
            return p;
        }

        Credito credito = creditos.findByIdParaActualizar(creditoId)
                .orElseThrow(() -> new RecursoNoEncontradoException("Crédito " + creditoId + " no existe"));
        if (credito.getEstado() != EstadoCredito.DESEMBOLSADO) {
            throw new ReglaNegocioException("Solo se pagan créditos desembolsados (estado actual " + credito.getEstado() + ")");
        }
        if (pagos.existsByCreditoIdAndEstado(creditoId, EstadoPago.PENDIENTE)) {
            throw new ConflictoException("Hay un pago en curso para este crédito; reintente con su mismo transaccionId");
        }
        Cuota cuota = cuotas.findFirstByCreditoIdAndEstadoOrderByNumeroAsc(creditoId, EstadoCuota.PENDIENTE)
                .orElseThrow(() -> new ReglaNegocioException("El crédito no tiene cuotas pendientes"));
        return pagos.save(new Pago(creditoId, cuota, transaccionId, ahora()));
    }

    private PagoResponse confirmar(Long pagoId) {
        Pago pago = cargar(pagoId);
        if (pago.getEstado() != EstadoPago.PENDIENTE) return PagoResponse.de(pago);

        Credito credito = creditos.findByIdParaActualizar(pago.getCreditoId()).orElseThrow();
        if (credito.getEstado() != EstadoCredito.DESEMBOLSADO) {
            throw new ReglaNegocioException("El crédito ya no está desembolsado (estado " + credito.getEstado() + ")");
        }
        pago.getCuota().marcarPagada(ahora());   // lanza si la cuota ya estaba pagada
        pago.cambiarEstado(EstadoPago.CONFIRMADO, null, ahora());

        if (!cuotas.existsByCreditoIdAndEstado(credito.getId(), EstadoCuota.PENDIENTE)) {
            credito.transicionar(EstadoCredito.CANCELADO);
            log.info("Crédito {} cancelado: última cuota pagada", credito.getId());
        }
        return PagoResponse.de(pago);
    }

    /** Compensación: devuelve el dinero debitado cuando el pago no se puede registrar. */
    private void compensar(Long pagoId, Long cuentaId, String motivo) {
        Pago pago = tx.execute(s -> cargar(pagoId));
        try {
            socios.reversar(cuentaId, pago.transaccionReverso(), pago.transaccionDebito(), motivo);
            tx.executeWithoutResult(s -> cargar(pagoId)
                    .cambiarEstado(EstadoPago.REVERSADO, "Débito reversado: " + motivo, ahora()));
            log.warn("Pago {} compensado: {}", pago.getTransaccionId(), motivo);
        } catch (ConflictoException yaReversado) {
            tx.executeWithoutResult(s -> cargar(pagoId)
                    .cambiarEstado(EstadoPago.REVERSADO, "Débito reversado: " + motivo, ahora()));
        } catch (RuntimeException e) {
            // Queda PENDIENTE: el reconciliador repetirá débito (idempotente), confirmación y compensación.
            log.error("No se pudo compensar el pago {}; queda pendiente", pago.getTransaccionId(), e);
        }
    }

    private Pago cargar(Long pagoId) {
        Pago p = pagos.findById(pagoId).orElseThrow(() -> new RecursoNoEncontradoException("Pago " + pagoId + " no existe"));
        p.getCuota().getNumero();
        return p;
    }

    private Instant ahora() {
        return Instant.now(clock).truncatedTo(java.time.temporal.ChronoUnit.SECONDS);
    }

    /** Usado por el reconciliador: errores esperables no deben detener el lote. */
    void reprocesar(Long pagoId) {
        try {
            ejecutar(pagoId);
        } catch (ServicioNoDisponibleException e) {
            log.warn("Pago {} sigue pendiente: {}", pagoId, e.getMessage());
        } catch (RuntimeException e) {
            log.info("Pago {} resuelto por el reconciliador con error: {}", pagoId, e.getMessage());
        }
    }
}

package ec.coop.creditos.pago;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/**
 * Recuperación hacia adelante: retoma los pagos que quedaron PENDIENTES por una caída
 * entre pasos de la saga. Es seguro porque el débito remoto es idempotente.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReconciliadorPagos {

    private final PagoRepository pagos;
    private final PagoService pagoService;
    private final Clock clock;

    @Value("${servicios.reconciliacion.antiguedad-segundos:30}")
    private long antiguedadSegundos;

    @Scheduled(fixedDelayString = "${servicios.reconciliacion.intervalo-ms:60000}", initialDelay = 30000)
    public void reconciliar() {
        Instant limite = Instant.now(clock).minusSeconds(antiguedadSegundos);
        var pendientes = pagos.findTop50ByEstadoAndCreadoEnBeforeOrderByIdAsc(EstadoPago.PENDIENTE, limite);
        if (!pendientes.isEmpty()) {
            log.info("Reconciliando {} pagos pendientes", pendientes.size());
            pendientes.forEach(p -> pagoService.reprocesar(p.getId()));
        }
    }
}

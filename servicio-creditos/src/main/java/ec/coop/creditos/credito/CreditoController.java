package ec.coop.creditos.credito;

import ec.coop.creditos.credito.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import ec.coop.creditos.seguridad.Permisos;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/creditos")
@RequiredArgsConstructor
public class CreditoController {

    private final CreditoService service;
    private final ec.coop.creditos.pago.PagoService pagoService;

    @PostMapping("/simulacion")
    @PreAuthorize(Permisos.OPERACION)
    public TablaResponse simular(@Valid @RequestBody SimulacionRequest req) {
        return service.simular(req);
    }

    /** Evalúa las reglas sin registrar la solicitud. */
    @PostMapping("/evaluacion")
    @PreAuthorize(Permisos.OPERACION)
    public EvaluacionPreviaResponse evaluar(@Valid @RequestBody SolicitudCreditoRequest req) {
        return service.evaluarPrevia(req);
    }

    @GetMapping("/resumen")
    @PreAuthorize(Permisos.LECTURA)
    public ResumenCreditosResponse resumen() {
        return service.resumen();
    }

    @PostMapping
    @PreAuthorize(Permisos.OPERACION)
    public ResponseEntity<CreditoResponse> solicitar(@Valid @RequestBody SolicitudCreditoRequest req) {
        CreditoResponse c = service.solicitar(req);
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(c.id()).toUri();
        return ResponseEntity.created(location).body(c);
    }

    @GetMapping
    @PreAuthorize(Permisos.LECTURA)
    public Page<CreditoResponse> listar(
            @RequestParam(required = false) Long socioId,
            @RequestParam(required = false) EstadoCredito estado,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.listar(socioId, estado, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permisos.LECTURA)
    public CreditoResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @GetMapping("/{id}/tabla-amortizacion")
    @PreAuthorize(Permisos.LECTURA)
    public TablaResponse tabla(@PathVariable Long id) {
        return service.tablaAmortizacion(id);
    }

    @PatchMapping("/{id}/aprobar")
    @PreAuthorize(Permisos.OPERACION)
    public CreditoResponse aprobar(@PathVariable Long id) {
        return service.aprobar(id);
    }

    @PatchMapping("/{id}/desembolsar")
    @PreAuthorize(Permisos.OPERACION)
    public CreditoResponse desembolsar(@PathVariable Long id) {
        return service.desembolsar(id);
    }

    @PostMapping("/{id}/pagos")
    @PreAuthorize(Permisos.OPERACION)
    public ec.coop.creditos.pago.dto.PagoResponse pagar(@PathVariable Long id,
            @Valid @RequestBody ec.coop.creditos.pago.dto.PagoRequest req) {
        return pagoService.pagarSiguienteCuota(id, req.transaccionId());
    }

    @GetMapping("/{id}/pagos")
    @PreAuthorize(Permisos.LECTURA)
    public java.util.List<ec.coop.creditos.pago.dto.PagoResponse> pagos(@PathVariable Long id) {
        return pagoService.pagos(id);
    }

    @GetMapping("/{id}/cuotas")
    @PreAuthorize(Permisos.LECTURA)
    public java.util.List<ec.coop.creditos.pago.dto.CuotaResponse> cuotas(@PathVariable Long id) {
        return pagoService.cuotas(id);
    }

    @PatchMapping("/{id}/rechazar")
    @PreAuthorize(Permisos.OPERACION)
    public CreditoResponse rechazar(@PathVariable Long id, @Valid @RequestBody RechazoRequest req) {
        return service.rechazar(id, req);
    }
}

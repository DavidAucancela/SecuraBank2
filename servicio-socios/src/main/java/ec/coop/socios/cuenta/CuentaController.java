package ec.coop.socios.cuenta;

import ec.coop.socios.cuenta.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import ec.coop.socios.seguridad.Permisos;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@RestController
@RequestMapping("/api/cuentas")
@RequiredArgsConstructor
public class CuentaController {

    /** Movimientos que solo registra el servicio de créditos. */
    private static final Set<TipoMovimiento> DE_CREDITO = EnumSet.of(TipoMovimiento.DESEMBOLSO_CREDITO, TipoMovimiento.PAGO_CREDITO);

    private final CuentaService service;

    @PostMapping
    @PreAuthorize(Permisos.OPERACION)
    public ResponseEntity<CuentaResponse> abrir(@Valid @RequestBody AbrirCuentaRequest req) {
        CuentaResponse c = service.abrir(req);
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(c.id()).toUri();
        return ResponseEntity.created(location).body(c);
    }

    @GetMapping
    @PreAuthorize(Permisos.LECTURA)
    public List<CuentaResponse> listarPorSocio(@RequestParam Long socioId) {
        return service.listarPorSocio(socioId);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permisos.LECTURA)
    public CuentaResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @PatchMapping("/{id}/cerrar")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public CuentaResponse cerrar(@PathVariable Long id) {
        return service.cerrar(id);
    }

    @PostMapping("/{id}/depositos")
    @PreAuthorize(Permisos.MOVIMIENTO)
    public MovimientoResponse depositar(@PathVariable Long id, @Valid @RequestBody OperacionRequest req, Authentication auth) {
        autorizarTipo(req, auth);
        return service.depositar(id, req);
    }

    @PostMapping("/{id}/retiros")
    @PreAuthorize(Permisos.MOVIMIENTO)
    public MovimientoResponse retirar(@PathVariable Long id, @Valid @RequestBody OperacionRequest req, Authentication auth) {
        autorizarTipo(req, auth);
        return service.retirar(id, req);
    }

    @PostMapping("/{id}/reversos")
    @PreAuthorize(Permisos.SISTEMA)
    public MovimientoResponse reversar(@PathVariable Long id, @Valid @RequestBody ReversoRequest req) {
        return service.reversar(id, req);
    }

    @GetMapping("/{id}/movimientos")
    @PreAuthorize(Permisos.LECTURA)
    public Page<MovimientoResponse> movimientos(
            @PathVariable Long id,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.movimientos(id, pageable);
    }

    /**
     * Un asesor no puede registrar un desembolso o pago de crédito a mano (saltaría la saga de créditos),
     * y el token de sistema solo registra esos movimientos.
     */
    static void autorizarTipo(OperacionRequest req, Authentication auth) {
        boolean sistema = auth.getAuthorities().stream().anyMatch(a -> "ROLE_SISTEMA".equals(a.getAuthority()));
        boolean deCredito = req.tipo() != null && DE_CREDITO.contains(req.tipo());
        if (deCredito != sistema) {
            throw new AccessDeniedException(sistema
                    ? "El servicio de créditos solo registra desembolsos y pagos"
                    : "Los movimientos de crédito los registra el servicio de créditos");
        }
    }
}

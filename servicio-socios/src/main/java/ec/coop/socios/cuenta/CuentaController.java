package ec.coop.socios.cuenta;

import ec.coop.socios.cuenta.dto.*;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;

@RestController
@RequestMapping("/api/cuentas")
@RequiredArgsConstructor
public class CuentaController {

    private final CuentaService service;

    @PostMapping
    public ResponseEntity<CuentaResponse> abrir(@Valid @RequestBody AbrirCuentaRequest req) {
        CuentaResponse c = service.abrir(req);
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(c.id()).toUri();
        return ResponseEntity.created(location).body(c);
    }

    @GetMapping
    public List<CuentaResponse> listarPorSocio(@RequestParam Long socioId) {
        return service.listarPorSocio(socioId);
    }

    @GetMapping("/{id}")
    public CuentaResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @PatchMapping("/{id}/cerrar")
    public CuentaResponse cerrar(@PathVariable Long id) {
        return service.cerrar(id);
    }

    @PostMapping("/{id}/depositos")
    public MovimientoResponse depositar(@PathVariable Long id, @Valid @RequestBody OperacionRequest req) {
        return service.depositar(id, req);
    }

    @PostMapping("/{id}/retiros")
    public MovimientoResponse retirar(@PathVariable Long id, @Valid @RequestBody OperacionRequest req) {
        return service.retirar(id, req);
    }

    @PostMapping("/{id}/reversos")
    public MovimientoResponse reversar(@PathVariable Long id, @Valid @RequestBody ReversoRequest req) {
        return service.reversar(id, req);
    }

    @GetMapping("/{id}/movimientos")
    public Page<MovimientoResponse> movimientos(
            @PathVariable Long id,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return service.movimientos(id, pageable);
    }
}

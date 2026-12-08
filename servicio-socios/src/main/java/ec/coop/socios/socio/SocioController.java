package ec.coop.socios.socio;

import ec.coop.socios.socio.dto.ActualizarSocioRequest;
import ec.coop.socios.socio.dto.CrearSocioRequest;
import ec.coop.socios.socio.dto.SocioResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/socios")
@RequiredArgsConstructor
public class SocioController {

    private final SocioService service;

    @PostMapping
    public ResponseEntity<SocioResponse> crear(@Valid @RequestBody CrearSocioRequest req) {
        SocioResponse creado = service.crear(req);
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(creado.id()).toUri();
        return ResponseEntity.created(location).body(creado);
    }

    @GetMapping
    public Page<SocioResponse> listar(@RequestParam(required = false) EstadoSocio estado,
                                      @PageableDefault(size = 20, sort = "apellidos") Pageable pageable) {
        return service.listar(estado, pageable);
    }

    @GetMapping("/{id}")
    public SocioResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @GetMapping("/cedula/{cedula}")
    public SocioResponse obtenerPorCedula(@PathVariable String cedula) {
        return service.obtenerPorCedula(cedula);
    }

    @PutMapping("/{id}")
    public SocioResponse actualizar(@PathVariable Long id, @Valid @RequestBody ActualizarSocioRequest req) {
        return service.actualizar(id, req);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> inactivar(@PathVariable Long id) {
        service.inactivar(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/activar")
    public SocioResponse activar(@PathVariable Long id) {
        return service.activar(id);
    }
}

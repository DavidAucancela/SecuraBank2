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
import org.springframework.security.access.prepost.PreAuthorize;
import ec.coop.socios.seguridad.Permisos;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/socios")
@RequiredArgsConstructor
public class SocioController {

    private final SocioService service;

    @PostMapping
    @PreAuthorize(Permisos.OPERACION)
    public ResponseEntity<SocioResponse> crear(@Valid @RequestBody CrearSocioRequest req) {
        SocioResponse creado = service.crear(req);
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(creado.id()).toUri();
        return ResponseEntity.created(location).body(creado);
    }

    @GetMapping
    @PreAuthorize(Permisos.LECTURA)
    public Page<SocioResponse> listar(@RequestParam(required = false) EstadoSocio estado,
                                      @PageableDefault(size = 20, sort = "apellidos") Pageable pageable) {
        return service.listar(estado, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize(Permisos.LECTURA)
    public SocioResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @GetMapping("/cedula/{cedula}")
    @PreAuthorize(Permisos.LECTURA)
    public SocioResponse obtenerPorCedula(@PathVariable String cedula) {
        return service.obtenerPorCedula(cedula);
    }

    @PutMapping("/{id}")
    @PreAuthorize(Permisos.OPERACION)
    public SocioResponse actualizar(@PathVariable Long id, @Valid @RequestBody ActualizarSocioRequest req) {
        return service.actualizar(id, req);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public ResponseEntity<Void> inactivar(@PathVariable Long id) {
        service.inactivar(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/{id}/activar")
    @PreAuthorize(Permisos.ADMINISTRACION)
    public SocioResponse activar(@PathVariable Long id) {
        return service.activar(id);
    }
}

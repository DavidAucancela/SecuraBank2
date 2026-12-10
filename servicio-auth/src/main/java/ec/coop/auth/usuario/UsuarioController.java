package ec.coop.auth.usuario;

import ec.coop.auth.common.ClienteHttp;
import ec.coop.auth.usuario.dto.ActualizarUsuarioRequest;
import ec.coop.auth.usuario.dto.ContrasenaTemporalResponse;
import ec.coop.auth.usuario.dto.CrearUsuarioRequest;
import ec.coop.auth.usuario.dto.UsuarioResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Administración de usuarios: solo ADMIN (también lo exige SecurityConfig para /api/usuarios/**). */
@RestController
@RequestMapping("/api/usuarios")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class UsuarioController {

    private final UsuarioService service;

    @GetMapping
    public Page<UsuarioResponse> listar(@RequestParam(required = false) String texto,
                                        @PageableDefault(size = 20, sort = "usuario") Pageable pageable) {
        return service.listar(texto, pageable);
    }

    @GetMapping("/{id}")
    public UsuarioResponse obtener(@PathVariable Long id) {
        return service.obtener(id);
    }

    @PostMapping
    public ResponseEntity<ContrasenaTemporalResponse> crear(@Valid @RequestBody CrearUsuarioRequest req,
                                                            Authentication auth, HttpServletRequest http) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(service.crear(req, auth.getName(), ClienteHttp.de(http).ip()));
    }

    @PutMapping("/{id}")
    public UsuarioResponse actualizar(@PathVariable Long id, @Valid @RequestBody ActualizarUsuarioRequest req,
                                      Authentication auth, HttpServletRequest http) {
        return service.actualizar(id, req, auth.getName(), ClienteHttp.de(http).ip());
    }

    @PatchMapping("/{id}/inactivar")
    public UsuarioResponse inactivar(@PathVariable Long id, Authentication auth, HttpServletRequest http) {
        return service.inactivar(id, auth.getName(), ClienteHttp.de(http).ip());
    }

    @PatchMapping("/{id}/activar")
    public UsuarioResponse activar(@PathVariable Long id, Authentication auth, HttpServletRequest http) {
        return service.activar(id, auth.getName(), ClienteHttp.de(http).ip());
    }

    @PatchMapping("/{id}/desbloquear")
    public UsuarioResponse desbloquear(@PathVariable Long id, Authentication auth, HttpServletRequest http) {
        return service.desbloquear(id, auth.getName(), ClienteHttp.de(http).ip());
    }

    @PostMapping("/{id}/restablecer-contrasena")
    public ResponseEntity<ContrasenaTemporalResponse> restablecer(@PathVariable Long id, Authentication auth,
                                                                  HttpServletRequest http) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(service.restablecerContrasena(id, auth.getName(), ClienteHttp.de(http).ip()));
    }
}

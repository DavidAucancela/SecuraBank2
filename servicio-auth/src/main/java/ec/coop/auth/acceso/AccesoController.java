package ec.coop.auth.acceso;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Bitácora de accesos, solo para administradores (regla en SecurityConfig). */
@RestController
@RequestMapping("/api/accesos")
@RequiredArgsConstructor
public class AccesoController {

    private final EventoAccesoRepository repo;

    @GetMapping
    @Transactional(readOnly = true)
    public Page<EventoAccesoResponse> listar(
            @RequestParam(required = false) String usuario,
            @RequestParam(required = false) TipoEvento tipo,
            @PageableDefault(size = 50, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        String filtro = usuario == null || usuario.isBlank() ? null : usuario.trim().toLowerCase();
        return repo.buscar(filtro, tipo, pageable).map(EventoAccesoResponse::de);
    }
}

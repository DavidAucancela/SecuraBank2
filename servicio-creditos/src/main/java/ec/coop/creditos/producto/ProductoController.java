package ec.coop.creditos.producto;

import ec.coop.creditos.seguridad.Permisos;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/productos")
@RequiredArgsConstructor
public class ProductoController {

    private final ProductoCreditoRepository repo;

    public record ProductoResponse(Long id, String codigo, String nombre, BigDecimal tasaAnual,
                                   BigDecimal montoMinimo, BigDecimal montoMaximo,
                                   int plazoMinimo, int plazoMaximo) {}

    @GetMapping
    @PreAuthorize(Permisos.LECTURA)
    public List<ProductoResponse> listar() {
        return repo.findByActivoTrueOrderByIdAsc().stream()
                .map(p -> new ProductoResponse(p.getId(), p.getCodigo(), p.getNombre(), p.getTasaAnual(),
                        p.getMontoMinimo(), p.getMontoMaximo(), p.getPlazoMinimo(), p.getPlazoMaximo()))
                .toList();
    }
}

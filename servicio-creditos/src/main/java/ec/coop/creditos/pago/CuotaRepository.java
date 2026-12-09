package ec.coop.creditos.pago;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CuotaRepository extends JpaRepository<Cuota, Long> {
    List<Cuota> findByCreditoIdOrderByNumeroAsc(Long creditoId);
    Optional<Cuota> findFirstByCreditoIdAndEstadoOrderByNumeroAsc(Long creditoId, EstadoCuota estado);
    boolean existsByCreditoIdAndEstado(Long creditoId, EstadoCuota estado);
}

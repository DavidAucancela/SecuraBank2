package ec.coop.creditos.pago;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface PagoRepository extends JpaRepository<Pago, Long> {
    Optional<Pago> findByTransaccionId(String transaccionId);
    long countByEstado(EstadoPago estado);
    boolean existsByCreditoIdAndEstado(Long creditoId, EstadoPago estado);
    List<Pago> findByCreditoIdOrderByIdDesc(Long creditoId);
    List<Pago> findTop50ByEstadoAndCreadoEnBeforeOrderByIdAsc(EstadoPago estado, Instant limite);
}

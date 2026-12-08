package ec.coop.socios.cuenta;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MovimientoRepository extends JpaRepository<Movimiento, Long> {
    Optional<Movimiento> findByTransaccionId(String transaccionId);
    Page<Movimiento> findByCuentaId(Long cuentaId, Pageable pageable);
}

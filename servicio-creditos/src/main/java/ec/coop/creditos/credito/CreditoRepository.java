package ec.coop.creditos.credito;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CreditoRepository extends JpaRepository<Credito, Long> {

    @Query("""
            select c from Credito c
            where (:socioId is null or c.socioId = :socioId)
              and (:estado is null or c.estado = :estado)
            """)
    Page<Credito> buscar(Long socioId, EstadoCredito estado, Pageable pageable);
}

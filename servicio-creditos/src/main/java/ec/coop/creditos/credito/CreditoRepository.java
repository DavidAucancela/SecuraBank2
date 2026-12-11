package ec.coop.creditos.credito;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface CreditoRepository extends JpaRepository<Credito, Long> {

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Credito c where c.id = :id")
    java.util.Optional<Credito> findByIdParaActualizar(Long id);

    @Query("""
            select c from Credito c
            where (:socioId is null or c.socioId = :socioId)
              and (:estado is null or c.estado = :estado)
            """)
    Page<Credito> buscar(Long socioId, EstadoCredito estado, Pageable pageable);

    /** Por estado: cantidad y suma de montos. */
    @Query("select c.estado, count(c), coalesce(sum(c.monto), 0) from Credito c group by c.estado")
    java.util.List<Object[]> totalesPorEstado();
}

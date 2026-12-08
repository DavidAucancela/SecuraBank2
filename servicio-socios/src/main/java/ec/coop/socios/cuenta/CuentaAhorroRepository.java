package ec.coop.socios.cuenta;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CuentaAhorroRepository extends JpaRepository<CuentaAhorro, Long> {

    List<CuentaAhorro> findBySocioIdOrderByIdAsc(Long socioId);

    /** SELECT ... FOR UPDATE: serializa las operaciones sobre el saldo de una misma cuenta. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CuentaAhorro c where c.id = :id")
    Optional<CuentaAhorro> findByIdParaActualizar(Long id);
}

package ec.coop.creditos.producto;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductoCreditoRepository extends JpaRepository<ProductoCredito, Long> {
    List<ProductoCredito> findByActivoTrueOrderByIdAsc();
}

package ec.coop.socios.socio;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SocioRepository extends JpaRepository<Socio, Long> {
    boolean existsByCedula(String cedula);
    Optional<Socio> findByCedula(String cedula);
    Page<Socio> findByEstado(EstadoSocio estado, Pageable pageable);
}

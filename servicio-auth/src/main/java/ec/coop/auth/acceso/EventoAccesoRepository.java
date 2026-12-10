package ec.coop.auth.acceso;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EventoAccesoRepository extends JpaRepository<EventoAcceso, Long> {

    @Query("""
            select e from EventoAcceso e
            where (:usuario is null or e.usuario = :usuario) and (:tipo is null or e.tipo = :tipo)""")
    Page<EventoAcceso> buscar(@Param("usuario") String usuario, @Param("tipo") TipoEvento tipo, Pageable pageable);
}

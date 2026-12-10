package ec.coop.auth.usuario;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    boolean existsByUsuario(String usuario);

    /** Bloqueo de fila: los intentos simultáneos se cuentan uno por uno y no superan el máximo. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.usuario = :usuario")
    Optional<Usuario> buscarParaIngreso(@Param("usuario") String usuario);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from Usuario u where u.id = :id")
    Optional<Usuario> buscarParaModificar(@Param("id") Long id);

    @Query("""
            select u from Usuario u
            where :texto is null or lower(u.usuario) like :texto or lower(u.nombre) like :texto""")
    Page<Usuario> buscar(@Param("texto") String texto, Pageable pageable);

    @Query("select count(u) from Usuario u join u.roles r where u.activo = true and r = :rol")
    long contarActivosConRol(@Param("rol") Rol rol);
}

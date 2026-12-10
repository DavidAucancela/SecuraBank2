package ec.coop.auth.sesion;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Optional;

public interface SesionTokenRepository extends JpaRepository<SesionToken, Long> {

    /** Con bloqueo: dos renovaciones simultáneas con el mismo token se atienden en orden. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from SesionToken t where t.hash = :hash")
    Optional<SesionToken> buscarPorHash(@Param("hash") String hash);

    @Modifying
    @Query("update SesionToken t set t.revocadoEn = :ahora where t.familia = :familia and t.revocadoEn is null")
    int revocarFamilia(@Param("familia") String familia, @Param("ahora") Instant ahora);

    @Modifying
    @Query("update SesionToken t set t.revocadoEn = :ahora where t.usuarioId = :usuarioId and t.revocadoEn is null")
    int revocarDeUsuario(@Param("usuarioId") Long usuarioId, @Param("ahora") Instant ahora);
}

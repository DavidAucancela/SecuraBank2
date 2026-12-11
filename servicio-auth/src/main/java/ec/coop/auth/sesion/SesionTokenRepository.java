package ec.coop.auth.sesion;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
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

    /** El último token de cada sesión abierta del usuario (el que todavía no se usó para renovar). */
    @Query("""
            select t from SesionToken t
            where t.usuarioId = :usuarioId and t.revocadoEn is null and t.usadoEn is null and t.expiraEn > :ahora
            order by t.creadoEn desc""")
    List<SesionToken> vigentesDeUsuario(@Param("usuarioId") Long usuarioId, @Param("ahora") Instant ahora);

    /** Cuándo empezó cada sesión: el primer token de su familia. */
    @Query("select t.familia, min(t.creadoEn) from SesionToken t where t.familia in :familias group by t.familia")
    List<Object[]> inicios(@Param("familias") Collection<String> familias);

    @Modifying
    @Query("""
            update SesionToken t set t.revocadoEn = :ahora
            where t.familia = :familia and t.usuarioId = :usuarioId and t.revocadoEn is null""")
    int revocarFamiliaDe(@Param("familia") String familia, @Param("usuarioId") Long usuarioId, @Param("ahora") Instant ahora);

    @Modifying
    @Query("""
            update SesionToken t set t.revocadoEn = :ahora
            where t.usuarioId = :usuarioId and t.familia <> :familia and t.revocadoEn is null and t.expiraEn > :ahora""")
    int revocarOtrasDe(@Param("usuarioId") Long usuarioId, @Param("familia") String familia, @Param("ahora") Instant ahora);

    /** Una sesión vencida ya no sirve ni para detectar reutilización: se puede borrar. */
    @Modifying
    @Query("delete from SesionToken t where t.expiraEn < :limite")
    int borrarVencidas(@Param("limite") Instant limite);
}

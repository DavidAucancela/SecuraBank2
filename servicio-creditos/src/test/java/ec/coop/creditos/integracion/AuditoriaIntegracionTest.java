package ec.coop.creditos.integracion;

import ec.coop.creditos.amortizacion.MetodoAmortizacion;
import ec.coop.creditos.common.ReglaNegocioException;
import ec.coop.creditos.credito.CreditoService;
import ec.coop.creditos.credito.EstadoCredito;
import ec.coop.creditos.credito.dto.SolicitudCreditoRequest;
import ec.coop.creditos.socios.SociosClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * Con MySQL real: las migraciones de Flyway (V1 a V3) se aplican de verdad y la autoría y los «cuatro ojos»
 * se guardan y se exigen sobre la base, no solo en memoria. Servicio de socios simulado.
 */
@SpringBootTest
@Testcontainers
class AuditoriaIntegracionTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @MockitoBean SociosClient socios;
    @Autowired CreditoService creditos;

    @BeforeEach
    void sociosQueCumplen() {
        when(socios.obtenerSocio(1L)).thenReturn(new SociosClient.SocioDto(1L, "1710034065", "ACTIVO",
                LocalDate.now().minusYears(2), new BigDecimal("3000")));
        when(socios.obtenerCuenta(1L)).thenReturn(new SociosClient.CuentaDto(1L, "4000000001", 1L,
                new BigDecimal("500"), "ACTIVA"));
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private static void como(String usuario) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(usuario, "n/a", AuthorityUtils.createAuthorityList("ROLE_ASESOR")));
    }

    private Long productoActivo() {
        return 1L;   // el catálogo inicial lo carga la migración V1
    }

    private SolicitudCreditoRequest solicitud() {
        return new SolicitudCreditoRequest(1L, 1L, productoActivo(), new BigDecimal("1000"), 12, MetodoAmortizacion.FRANCES);
    }

    @Test
    void quienSolicitaNoApruebaYOtraPersonaSiYQuedaGuardado() {
        como("asesor1");
        var creado = creditos.solicitar(solicitud());
        assertEquals("asesor1", creado.solicitadoPor());

        // sobre la base: la restricción se aplica con lo que se guardó, no con lo que quedó en memoria
        var e = assertThrows(ReglaNegocioException.class, () -> creditos.aprobar(creado.id()));
        assertTrue(e.getMessage().contains("otra persona"));
        assertEquals(EstadoCredito.SOLICITADO, creditos.obtener(creado.id()).estado());

        como("asesor2");
        var aprobado = creditos.aprobar(creado.id());
        assertEquals(EstadoCredito.APROBADO, aprobado.estado());

        var releido = creditos.obtener(creado.id());
        assertEquals("asesor1", releido.solicitadoPor());
        assertEquals("asesor2", releido.resueltoPor());
        assertNull(releido.desembolsadoPor());
    }

    @Test
    void elResumenCuentaPorEstado() {
        como("asesor1");
        var antes = creditos.resumen().porEstado().get(EstadoCredito.SOLICITADO);
        creditos.solicitar(solicitud());
        var resumen = creditos.resumen();
        assertEquals(antes + 1, resumen.porEstado().get(EstadoCredito.SOLICITADO));
        assertTrue(resumen.montoPorDecidir().compareTo(new BigDecimal("1000")) >= 0);
    }
}

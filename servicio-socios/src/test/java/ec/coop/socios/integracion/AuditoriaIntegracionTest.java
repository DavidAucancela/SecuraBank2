package ec.coop.socios.integracion;

import ec.coop.socios.cuenta.CuentaService;
import ec.coop.socios.cuenta.dto.AbrirCuentaRequest;
import ec.coop.socios.cuenta.dto.OperacionRequest;
import ec.coop.socios.socio.SocioService;
import ec.coop.socios.socio.dto.ActualizarSocioRequest;
import ec.coop.socios.socio.dto.CrearSocioRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Con MySQL real: las columnas de «quién lo hizo» se llenan al guardar y no se pisan al modificar. */
@SpringBootTest
@Testcontainers
class AuditoriaIntegracionTest {

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired SocioService socios;
    @Autowired CuentaService cuentas;

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    private static void como(String sub, String rol, String actor) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(sub, "n/a", AuthorityUtils.createAuthorityList("ROLE_" + rol)));
        var req = new MockHttpServletRequest();
        if (actor != null) req.addHeader("X-Actor", actor);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
    }

    @Test
    void elSocioRecuerdaQuienLoCreoYQuienHizoElUltimoCambio() {
        como("asesor1", "ASESOR", null);
        var creado = socios.crear(new CrearSocioRequest("1710034065", "Ana", "Pérez", null, null, new BigDecimal("1000")));
        assertEquals("asesor1", creado.creadoPor());
        assertEquals("asesor1", creado.modificadoPor());

        como("admin", "ADMIN", null);
        var editado = socios.actualizar(creado.id(), new ActualizarSocioRequest("Ana María", "Pérez", null, null, new BigDecimal("1200")));
        assertEquals("asesor1", editado.creadoPor(), "quien lo creó no cambia");
        assertEquals("admin", editado.modificadoPor());
    }

    @Test
    void losMovimientosSeAtribuyenALaPersonaAunqueLosRegistreElServicio() {
        como("asesor1", "ASESOR", null);
        var socio = socios.crear(new CrearSocioRequest("1710034073", "Luis", "Mora", null, null, new BigDecimal("900")));
        var cuenta = cuentas.abrir(new AbrirCuentaRequest(socio.id()));
        assertEquals("asesor1", cuenta.abiertaPor());

        var deposito = cuentas.depositar(cuenta.id(), new OperacionRequest(UUID.randomUUID().toString(), new BigDecimal("50.00"), null, null));
        assertEquals("asesor1", deposito.registradoPor());

        // servicio-creditos desembolsa a nombre de quien lo ordenó
        como("servicio-creditos", "SISTEMA", "asesor2");
        var desembolso = cuentas.depositar(cuenta.id(), new OperacionRequest("CRED-1-DESEMBOLSO", new BigDecimal("200.00"),
                ec.coop.socios.cuenta.TipoMovimiento.DESEMBOLSO_CREDITO, "Desembolso crédito 1"));
        assertEquals("asesor2", desembolso.registradoPor());
    }

    @Test
    void sinSesionElAutorQuedaVacio() {
        var socio = socios.crear(new CrearSocioRequest("1710034081", "Eva", "Ríos", null, null, new BigDecimal("700")));
        assertNull(socio.creadoPor());
    }
}

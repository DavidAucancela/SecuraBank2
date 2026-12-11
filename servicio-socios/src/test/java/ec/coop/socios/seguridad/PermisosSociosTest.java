package ec.coop.socios.seguridad;

import ec.coop.socios.cuenta.CuentaController;
import ec.coop.socios.cuenta.CuentaService;
import ec.coop.socios.cuenta.EstadoCuenta;
import ec.coop.socios.cuenta.TipoMovimiento;
import ec.coop.socios.cuenta.dto.CuentaResponse;
import ec.coop.socios.cuenta.dto.MovimientoResponse;
import ec.coop.socios.socio.EstadoSocio;
import ec.coop.socios.socio.SocioController;
import ec.coop.socios.socio.SocioService;
import ec.coop.socios.socio.dto.SocioResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Matriz de permisos: cada endpoint con cada rol. Un rol permitido no recibe 401 ni 403;
 * uno no permitido recibe 403 ProblemDetail. Sin token, siempre 401.
 */
@WebMvcTest({SocioController.class, CuentaController.class})
@Import({SecurityConfig.class, ProblemasSeguridad.class})
class PermisosSociosTest {

    /** SIN_ROLES: token de quien aún no cambió la contraseña temporal. */
    enum Perfil { ADMIN, ASESOR, SISTEMA, INVITADO, SIN_ROLES }

    static final String SOCIO = """
            {"cedula":"1710034065","nombres":"Ana","apellidos":"Pérez","ingresosMensuales":1000}""";
    static final String SOCIO_EDITADO = """
            {"nombres":"Ana","apellidos":"Pérez","ingresosMensuales":1000}""";

    @Autowired MockMvc mvc;
    @MockitoBean SocioService socios;
    @MockitoBean CuentaService cuentas;

    @BeforeEach
    void respuestas() {
        var socio = new SocioResponse(1L, "1710034065", "Ana", "Pérez", null, null, BigDecimal.TEN, LocalDate.now(), EstadoSocio.ACTIVO, null, null);
        var cuenta = new CuentaResponse(1L, "4000000001", 1L, BigDecimal.TEN, EstadoCuenta.ACTIVA, LocalDate.now(), null);
        var mov = new MovimientoResponse(1L, 1L, TipoMovimiento.DEPOSITO, BigDecimal.ONE, BigDecimal.TEN, "tx", null, false, Instant.now(), null);
        when(socios.crear(any())).thenReturn(socio);
        when(socios.obtener(anyLong())).thenReturn(socio);
        when(socios.obtenerPorCedula(anyString())).thenReturn(socio);
        when(socios.actualizar(anyLong(), any())).thenReturn(socio);
        when(socios.activar(anyLong())).thenReturn(socio);
        when(socios.listar(any(), any())).thenReturn(new PageImpl<>(List.of(socio)));
        when(cuentas.abrir(any())).thenReturn(cuenta);
        when(cuentas.obtener(anyLong())).thenReturn(cuenta);
        when(cuentas.cerrar(anyLong())).thenReturn(cuenta);
        when(cuentas.listarPorSocio(anyLong())).thenReturn(List.of(cuenta));
        when(cuentas.depositar(anyLong(), any())).thenReturn(mov);
        when(cuentas.retirar(anyLong(), any())).thenReturn(mov);
        when(cuentas.reversar(anyLong(), any())).thenReturn(mov);
        when(cuentas.movimientos(anyLong(), any())).thenReturn(new PageImpl<>(List.of(mov)));
    }

    @ParameterizedTest(name = "{0} {1} {3} → {4}")
    @CsvSource(delimiter = '|', textBlock = """
            GET    | /api/socios                     |                 |                    | ADMIN,ASESOR,SISTEMA,INVITADO
            GET    | /api/socios/1                   |                 |                    | ADMIN,ASESOR,SISTEMA,INVITADO
            GET    | /api/socios/cedula/1710034065   |                 |                    | ADMIN,ASESOR,SISTEMA,INVITADO
            POST   | /api/socios                     | SOCIO           |                    | ADMIN,ASESOR
            PUT    | /api/socios/1                   | SOCIO_EDITADO   |                    | ADMIN,ASESOR
            DELETE | /api/socios/1                   |                 |                    | ADMIN
            PATCH  | /api/socios/1/activar           |                 |                    | ADMIN
            POST   | /api/cuentas                    | ABRIR           |                    | ADMIN,ASESOR
            GET    | /api/cuentas?socioId=1          |                 |                    | ADMIN,ASESOR,SISTEMA,INVITADO
            GET    | /api/cuentas/1                  |                 |                    | ADMIN,ASESOR,SISTEMA,INVITADO
            GET    | /api/cuentas/1/movimientos      |                 |                    | ADMIN,ASESOR,SISTEMA,INVITADO
            PATCH  | /api/cuentas/1/cerrar           |                 |                    | ADMIN
            POST   | /api/cuentas/1/depositos        | OPERACION       | DEPOSITO           | ADMIN,ASESOR
            POST   | /api/cuentas/1/retiros          | OPERACION       | RETIRO             | ADMIN,ASESOR
            POST   | /api/cuentas/1/depositos        | OPERACION       | DESEMBOLSO_CREDITO | SISTEMA
            POST   | /api/cuentas/1/retiros          | OPERACION       | PAGO_CREDITO       | SISTEMA
            POST   | /api/cuentas/1/reversos         | REVERSO         |                    | SISTEMA
            """)
    void cadaPerfilAccedeSoloALoQueLeCorresponde(String metodo, String ruta, String cuerpo, String tipo,
                                                 String permitidos) throws Exception {
        Set<String> ok = Set.copyOf(Arrays.asList(permitidos.split(",")));
        for (Perfil perfil : Perfil.values()) {
            var res = mvc.perform(peticion(metodo, ruta, cuerpo, tipo).with(jwt().authorities(autoridades(perfil))))
                    .andReturn().getResponse();
            if (ok.contains(perfil.name())) {
                assertTrue(res.getStatus() < 400, perfil + " debería poder: " + res.getStatus() + " " + res.getContentAsString());
            } else {
                assertEquals(403, res.getStatus(), perfil + " no debería poder");
                assertTrue(res.getContentType().startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE));
            }
        }
        assertEquals(401, mvc.perform(peticion(metodo, ruta, cuerpo, tipo)).andReturn().getResponse().getStatus(),
                "sin token");
    }

    @Test
    void sinTokenResponde401ProblemDetail() throws Exception {
        mvc.perform(request(HttpMethod.GET, "/api/socios/1"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("No autenticado"));
    }

    private static MockHttpServletRequestBuilder peticion(String metodo, String ruta, String cuerpo, String tipo) {
        var req = request(HttpMethod.valueOf(metodo), ruta);
        if (cuerpo == null) return req;
        String json = switch (cuerpo) {
            case "SOCIO" -> SOCIO;
            case "SOCIO_EDITADO" -> SOCIO_EDITADO;
            case "ABRIR" -> "{\"socioId\":1}";
            case "OPERACION" -> "{\"transaccionId\":\"tx-1\",\"monto\":10,\"tipo\":\"" + tipo + "\"}";
            case "REVERSO" -> "{\"transaccionId\":\"tx-2\",\"transaccionOriginalId\":\"tx-1\"}";
            default -> throw new IllegalArgumentException(cuerpo);
        };
        return req.contentType(MediaType.APPLICATION_JSON).content(json);
    }

    private static List<GrantedAuthority> autoridades(Perfil perfil) {
        return perfil == Perfil.SIN_ROLES ? List.of() : List.of(new SimpleGrantedAuthority("ROLE_" + perfil.name()));
    }
}

package ec.coop.creditos.seguridad;

import ec.coop.creditos.amortizacion.MetodoAmortizacion;
import ec.coop.creditos.credito.CreditoController;
import ec.coop.creditos.credito.CreditoService;
import ec.coop.creditos.credito.EstadoCredito;
import ec.coop.creditos.credito.dto.CreditoResponse;
import ec.coop.creditos.credito.dto.TablaResponse;
import ec.coop.creditos.pago.EstadoPago;
import ec.coop.creditos.pago.PagoService;
import ec.coop.creditos.pago.dto.PagoResponse;
import ec.coop.creditos.producto.ProductoController;
import ec.coop.creditos.producto.ProductoCreditoRepository;
import org.junit.jupiter.api.BeforeEach;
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

import ec.coop.creditos.credito.dto.EvaluacionPreviaResponse;
import ec.coop.creditos.credito.dto.ResumenCreditosResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Matriz de permisos de créditos: cada endpoint con cada rol; sin token, 401. */
@WebMvcTest({CreditoController.class, ProductoController.class})
@Import({SecurityConfig.class, ProblemasSeguridad.class})
class PermisosCreditosTest {

    enum Perfil { ADMIN, ASESOR, SISTEMA, INVITADO, SIN_ROLES }

    static final String SOLICITUD = """
            {"socioId":1,"cuentaId":1,"productoId":1,"monto":1000,"plazoMeses":12,"metodo":"FRANCES"}""";
    static final String SIMULACION = """
            {"productoId":1,"monto":1000,"plazoMeses":12,"metodo":"FRANCES"}""";

    @Autowired MockMvc mvc;
    @MockitoBean CreditoService creditos;
    @MockitoBean PagoService pagos;
    @MockitoBean ProductoCreditoRepository productos;

    @BeforeEach
    void respuestas() {
        var credito = new CreditoResponse(1L, 1L, 1L, "CONSUMO", BigDecimal.TEN, BigDecimal.ONE, 12,
                MetodoAmortizacion.FRANCES, BigDecimal.ONE, EstadoCredito.SOLICITADO, true, List.of(), null,
                Instant.now(), null, null, "asesor1", null, null);
        var tabla = new TablaResponse(MetodoAmortizacion.FRANCES, BigDecimal.TEN, BigDecimal.ONE, 12,
                BigDecimal.ONE, BigDecimal.ONE, BigDecimal.TEN, List.of());
        var pago = new PagoResponse(1L, 1L, 1, "tx", BigDecimal.ONE, EstadoPago.CONFIRMADO, null, "asesor1", Instant.now(), Instant.now());
        when(creditos.simular(any())).thenReturn(tabla);
        when(creditos.solicitar(any())).thenReturn(credito);
        when(creditos.evaluarPrevia(any())).thenReturn(new EvaluacionPreviaResponse(true, List.of(), BigDecimal.ONE));
        when(creditos.resumen()).thenReturn(new ResumenCreditosResponse(Map.of(), BigDecimal.ZERO, BigDecimal.ZERO, 0));
        when(creditos.listar(any(), any(), any())).thenReturn(new PageImpl<>(List.of(credito)));
        when(creditos.obtener(anyLong())).thenReturn(credito);
        when(creditos.tablaAmortizacion(anyLong())).thenReturn(tabla);
        when(creditos.aprobar(anyLong())).thenReturn(credito);
        when(creditos.rechazar(anyLong(), any())).thenReturn(credito);
        when(creditos.desembolsar(anyLong())).thenReturn(credito);
        when(pagos.pagarSiguienteCuota(anyLong(), anyString())).thenReturn(pago);
        when(pagos.pagos(anyLong())).thenReturn(List.of(pago));
        when(pagos.cuotas(anyLong())).thenReturn(List.of());
        when(productos.findByActivoTrueOrderByIdAsc()).thenReturn(List.of());
    }

    @ParameterizedTest(name = "{0} {1} → {3}")
    @CsvSource(delimiter = '|', textBlock = """
            GET    | /api/productos                     |            | ADMIN,ASESOR,SISTEMA,INVITADO
            POST   | /api/creditos/simulacion           | SIMULACION | ADMIN,ASESOR,INVITADO
            POST   | /api/creditos                      | SOLICITUD  | ADMIN,ASESOR
            POST   | /api/creditos/evaluacion           | SOLICITUD  | ADMIN,ASESOR,INVITADO
            GET    | /api/creditos/resumen              |            | ADMIN,ASESOR,SISTEMA,INVITADO
            GET    | /api/creditos                      |            | ADMIN,ASESOR,SISTEMA,INVITADO
            GET    | /api/creditos/1                    |            | ADMIN,ASESOR,SISTEMA,INVITADO
            GET    | /api/creditos/1/tabla-amortizacion |            | ADMIN,ASESOR,SISTEMA,INVITADO
            GET    | /api/creditos/1/cuotas             |            | ADMIN,ASESOR,SISTEMA,INVITADO
            GET    | /api/creditos/1/pagos              |            | ADMIN,ASESOR,SISTEMA,INVITADO
            PATCH  | /api/creditos/1/aprobar            |            | ADMIN,ASESOR
            PATCH  | /api/creditos/1/rechazar           | RECHAZO    | ADMIN,ASESOR
            PATCH  | /api/creditos/1/desembolsar        |            | ADMIN,ASESOR
            POST   | /api/creditos/1/pagos              | PAGO       | ADMIN,ASESOR
            """)
    void cadaPerfilAccedeSoloALoQueLeCorresponde(String metodo, String ruta, String cuerpo, String permitidos) throws Exception {
        Set<String> ok = Set.copyOf(Arrays.asList(permitidos.split(",")));
        for (Perfil perfil : Perfil.values()) {
            var res = mvc.perform(peticion(metodo, ruta, cuerpo).with(jwt().authorities(autoridades(perfil))))
                    .andReturn().getResponse();
            if (ok.contains(perfil.name())) {
                assertTrue(res.getStatus() < 400, perfil + " debería poder: " + res.getStatus() + " " + res.getContentAsString());
            } else {
                assertEquals(403, res.getStatus(), perfil + " no debería poder");
                assertTrue(res.getContentType().startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE));
            }
        }
        assertEquals(401, mvc.perform(peticion(metodo, ruta, cuerpo)).andReturn().getResponse().getStatus(), "sin token");
    }

    private static MockHttpServletRequestBuilder peticion(String metodo, String ruta, String cuerpo) {
        var req = request(HttpMethod.valueOf(metodo), ruta);
        if (cuerpo == null) return req;
        String json = switch (cuerpo) {
            case "SOLICITUD" -> SOLICITUD;
            case "SIMULACION" -> SIMULACION;
            case "RECHAZO" -> "{\"motivo\":\"Sin capacidad de pago\"}";
            case "PAGO" -> "{\"transaccionId\":\"tx-1\"}";
            default -> throw new IllegalArgumentException(cuerpo);
        };
        return req.contentType(MediaType.APPLICATION_JSON).content(json);
    }

    private static List<GrantedAuthority> autoridades(Perfil perfil) {
        return perfil == Perfil.SIN_ROLES ? List.of() : List.of(new SimpleGrantedAuthority("ROLE_" + perfil.name()));
    }
}

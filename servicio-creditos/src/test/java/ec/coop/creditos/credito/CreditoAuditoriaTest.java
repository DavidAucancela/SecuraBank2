package ec.coop.creditos.credito;

import ec.coop.creditos.amortizacion.CalculadoraAmortizacion;
import ec.coop.creditos.amortizacion.MetodoAmortizacion;
import ec.coop.creditos.common.ReglaNegocioException;
import ec.coop.creditos.credito.dto.CreditoResponse;
import ec.coop.creditos.credito.dto.RechazoRequest;
import ec.coop.creditos.credito.dto.SolicitudCreditoRequest;
import ec.coop.creditos.pago.CuotaRepository;
import ec.coop.creditos.pago.PagoRepository;
import ec.coop.creditos.producto.ProductoCredito;
import ec.coop.creditos.producto.ProductoCreditoRepository;
import ec.coop.creditos.reglas.EvaluadorReglas;
import ec.coop.creditos.reglas.ResultadoRegla;
import ec.coop.creditos.socios.SociosClient;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** «Cuatro ojos» y atribución: quién solicitó, quién resolvió y qué pasa si es la misma persona. */
@ExtendWith(MockitoExtension.class)
class CreditoAuditoriaTest {

    @Mock CreditoRepository creditos;
    @Mock ProductoCreditoRepository productos;
    @Mock SociosClient socios;
    @Mock CuotaRepository cuotas;
    @Mock PagoRepository pagos;

    CreditoService service;

    @BeforeEach
    void setUp() {
        service = new CreditoService(creditos, productos, new CalculadoraAmortizacion(), mock(EvaluadorReglas.class), socios,
                Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC), cuotas, pagos, new TransactionTemplate());
    }

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
    }

    private static void como(String usuario, String rol) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(usuario, "n/a", AuthorityUtils.createAuthorityList("ROLE_" + rol)));
    }

    private Credito solicitadoPor(String solicitante) {
        Credito c = new Credito();
        c.setId(7L);
        c.setSocioId(1L);
        c.setCuentaId(1L);
        c.setMonto(new BigDecimal("1000"));
        c.setCuotaMaxima(new BigDecimal("100"));
        c.setSolicitadoPor(solicitante);
        var producto = new ProductoCredito();
        producto.setCodigo("CONSUMO");
        c.setProducto(producto);
        when(creditos.findById(7L)).thenReturn(Optional.of(c));
        return c;
    }

    /** Un socio y una cuenta que cumplen todas las reglas. */
    private void datosQueCumplen() {
        when(socios.obtenerSocio(1L)).thenReturn(new SociosClient.SocioDto(1L, "1710034065", "ACTIVO", LocalDate.of(2020, 1, 1), new BigDecimal("2000")));
        when(socios.obtenerCuenta(1L)).thenReturn(new SociosClient.CuentaDto(1L, "4000000001", 1L, new BigDecimal("500"), "ACTIVA"));
        var evaluador = mock(EvaluadorReglas.class);
        when(evaluador.evaluar(any())).thenReturn(List.of(new ResultadoRegla(ec.coop.creditos.reglas.Regla.SOCIO_ACTIVO, true, "ok")));
        service = new CreditoService(creditos, productos, new CalculadoraAmortizacion(), evaluador, socios,
                Clock.fixed(Instant.parse("2026-12-10T12:00:00Z"), ZoneOffset.UTC), cuotas, pagos, new TransactionTemplate());
    }

    @Test
    void quienSolicitaNoPuedeAprobarSuPropiaSolicitud() {
        solicitadoPor("asesor1");
        como("asesor1", "ASESOR");
        var e = assertThrows(ReglaNegocioException.class, () -> service.aprobar(7L));
        assertTrue(e.getMessage().contains("otra persona"));
        verifyNoInteractions(socios);   // ni siquiera se evalúan las reglas
    }

    @Test
    void ensenaElMismoLimiteAUnAdministrador() {
        Credito c = solicitadoPor("admin");
        como("admin", "ADMIN");
        assertThrows(ReglaNegocioException.class, () -> service.aprobar(7L));
        assertEquals(EstadoCredito.SOLICITADO, c.getEstado());
        assertNull(c.getResueltoPor());
    }

    @Test
    void otraPersonaPuedeAprobarYQuedaRegistrada() {
        Credito c = solicitadoPor("asesor1");
        datosQueCumplen();
        como("admin", "ADMIN");
        CreditoResponse r = service.aprobar(7L);
        assertEquals(EstadoCredito.APROBADO, r.estado());
        assertEquals("asesor1", r.solicitadoPor());
        assertEquals("admin", r.resueltoPor());
        assertEquals("admin", c.getResueltoPor());
    }

    @Test
    void quienSolicitaSiPuedeRetirarSuSolicitudRechazandola() {
        solicitadoPor("asesor1");
        como("asesor1", "ASESOR");
        CreditoResponse r = service.rechazar(7L, new RechazoRequest("El socio desistió"));
        assertEquals(EstadoCredito.RECHAZADO, r.estado());
        assertEquals("asesor1", r.resueltoPor());
    }

    @Test
    void losCreditosAnterioresALaAuditoriaNoSeRestringen() {
        solicitadoPor(null);
        datosQueCumplen();
        como("asesor1", "ASESOR");
        assertEquals(EstadoCredito.APROBADO, service.aprobar(7L).estado());
    }

    @Test
    void laSolicitudRegistraQuienLaHizo() {
        var producto = new ProductoCredito();
        producto.setId(1L); producto.setCodigo("CONSUMO"); producto.setActivo(true);
        producto.setTasaAnual(new BigDecimal("12")); producto.setMontoMinimo(new BigDecimal("100"));
        producto.setMontoMaximo(new BigDecimal("5000")); producto.setPlazoMinimo(3); producto.setPlazoMaximo(36);
        when(productos.findById(1L)).thenReturn(Optional.of(producto));
        when(creditos.save(any())).thenAnswer(i -> i.getArgument(0));
        datosQueCumplen();
        como("asesor1", "ASESOR");
        var r = service.solicitar(new SolicitudCreditoRequest(1L, 1L, 1L, new BigDecimal("1000"), 12, MetodoAmortizacion.FRANCES));
        assertEquals("asesor1", r.solicitadoPor());
        assertNull(r.resueltoPor());
    }

    @Test
    void laEvaluacionPreviaNoGuardaNada() {
        var producto = new ProductoCredito();
        producto.setId(1L); producto.setCodigo("CONSUMO"); producto.setActivo(true);
        producto.setTasaAnual(new BigDecimal("12")); producto.setMontoMinimo(new BigDecimal("100"));
        producto.setMontoMaximo(new BigDecimal("5000")); producto.setPlazoMinimo(3); producto.setPlazoMaximo(36);
        when(productos.findById(1L)).thenReturn(Optional.of(producto));
        datosQueCumplen();
        var r = service.evaluarPrevia(new SolicitudCreditoRequest(1L, 1L, 1L, new BigDecimal("1000"), 12, MetodoAmortizacion.FRANCES));
        assertTrue(r.cumpleReglas());
        assertTrue(r.cuotaMaxima().signum() > 0);
        verify(creditos, never()).save(any());
    }
}

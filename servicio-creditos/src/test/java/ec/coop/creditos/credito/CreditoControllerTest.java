package ec.coop.creditos.credito;

import ec.coop.creditos.common.ConflictoException;
import ec.coop.creditos.common.ReglaNegocioException;
import ec.coop.creditos.common.ServicioNoDisponibleException;
import ec.coop.creditos.pago.PagoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import ec.coop.creditos.seguridad.ProblemasSeguridad;
import ec.coop.creditos.seguridad.SecurityConfig;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Contrato HTTP de créditos: validación y traducción de excepciones a códigos y ProblemDetail. */
@WebMvcTest(CreditoController.class)
@Import({SecurityConfig.class, ProblemasSeguridad.class})
@WithMockUser(roles = "ASESOR")
class CreditoControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean CreditoService service;
    @MockitoBean PagoService pagoService;

    @Test
    void solicitudIncompletaDevuelve400ConCampos() throws Exception {
        mvc.perform(post("/api/creditos").contentType(MediaType.APPLICATION_JSON).content("""
                        {"socioId":1,"monto":-5,"plazoMeses":400,"metodo":"FRANCES"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.cuentaId").exists())
                .andExpect(jsonPath("$.errores.productoId").exists())
                .andExpect(jsonPath("$.errores.monto").exists())
                .andExpect(jsonPath("$.errores.plazoMeses").exists());
        verifyNoInteractions(service);
    }

    @Test
    void metodoDeAmortizacionDesconocidoEsSolicitudMalFormada() throws Exception {
        mvc.perform(post("/api/creditos/simulacion").contentType(MediaType.APPLICATION_JSON).content("""
                        {"productoId":1,"monto":1000,"plazoMeses":12,"metodo":"INGLES"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Solicitud mal formada"));
    }

    @Test
    void rechazoSinMotivoDevuelve400() throws Exception {
        mvc.perform(patch("/api/creditos/1/rechazar").contentType(MediaType.APPLICATION_JSON).content("{\"motivo\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.motivo").exists());
    }

    @Test
    void transicionInvalidaEsReglaDeNegocio422() throws Exception {
        when(service.aprobar(1L)).thenThrow(new ReglaNegocioException("No se puede pasar de RECHAZADO a APROBADO"));
        mvc.perform(patch("/api/creditos/1/aprobar"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("No se puede pasar de RECHAZADO a APROBADO"));
    }

    @Test
    void pagoConTransaccionIdInvalidoDevuelve400() throws Exception {
        mvc.perform(post("/api/creditos/1/pagos").contentType(MediaType.APPLICATION_JSON).content("{\"transaccionId\":\"a b;c\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.transaccionId").value("solo letras, dígitos y guiones"));
        verifyNoInteractions(pagoService);
    }

    @Test
    void pagoEnCursoDevuelve409() throws Exception {
        when(pagoService.pagarSiguienteCuota(eq(1L), any())).thenThrow(new ConflictoException("Ya hay un pago en curso"));
        mvc.perform(post("/api/creditos/1/pagos").contentType(MediaType.APPLICATION_JSON).content("{\"transaccionId\":\"tx-1\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void socioCaidoDevuelve503ParaQueElClienteReintente() throws Exception {
        when(pagoService.pagarSiguienteCuota(eq(1L), any()))
                .thenThrow(new ServicioNoDisponibleException("Servicio de socios no disponible", null));
        mvc.perform(post("/api/creditos/1/pagos").contentType(MediaType.APPLICATION_JSON).content("{\"transaccionId\":\"tx-1\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.title").value("Servicio no disponible"));
    }
}

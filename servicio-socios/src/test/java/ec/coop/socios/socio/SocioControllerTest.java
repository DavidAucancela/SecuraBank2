package ec.coop.socios.socio;

import ec.coop.socios.common.RecursoNoEncontradoException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import ec.coop.socios.seguridad.ProblemasSeguridad;
import ec.coop.socios.seguridad.SecurityConfig;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Contrato HTTP: validación y formato ProblemDetail de los errores. */
@WebMvcTest(SocioController.class)
@Import({SecurityConfig.class, ProblemasSeguridad.class})
@WithMockUser(roles = "ASESOR")
class SocioControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean SocioService service;

    @Test
    void datosInvalidosDevuelven400ConErroresPorCampo() throws Exception {
        mvc.perform(post("/api/socios").contentType(MediaType.APPLICATION_JSON).content("""
                        {"cedula":"1710034066","nombres":"","apellidos":"Pérez",
                         "telefono":"123","ingresosMensuales":-1}"""))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Datos inválidos"))
                .andExpect(jsonPath("$.errores.cedula").exists())
                .andExpect(jsonPath("$.errores.nombres").exists())
                .andExpect(jsonPath("$.errores.telefono").value("teléfono inválido"))
                .andExpect(jsonPath("$.errores.ingresosMensuales").exists());
        verifyNoInteractions(service);
    }

    @Test
    void jsonMalFormadoDevuelve400() throws Exception {
        mvc.perform(post("/api/socios").contentType(MediaType.APPLICATION_JSON).content("{no es json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Solicitud mal formada"));
    }

    @Test
    void idNoNumericoDevuelve400() throws Exception {
        mvc.perform(get("/api/socios/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Solicitud mal formada"));
    }

    @Test
    void socioInexistenteDevuelve404() throws Exception {
        when(service.obtener(99L)).thenThrow(new RecursoNoEncontradoException("Socio 99 no existe"));
        mvc.perform(get("/api/socios/99"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Socio 99 no existe"));
    }

    @Test
    void metodoNoPermitidoTambienEsProblemDetail() throws Exception {
        mvc.perform(patch("/api/socios"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Método no permitido"))
                .andExpect(jsonPath("$.detail").value("El método PATCH no está permitido en este recurso"));
    }

    @Test
    void errorInesperadoNoFiltraDetallesInternos() throws Exception {
        when(service.obtener(any())).thenThrow(new IllegalStateException("SQL secreto: SELECT * FROM socio"));
        mvc.perform(get("/api/socios/1"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.title").value("Error interno"))
                .andExpect(content().string(not(containsString("SQL secreto"))));
    }
}

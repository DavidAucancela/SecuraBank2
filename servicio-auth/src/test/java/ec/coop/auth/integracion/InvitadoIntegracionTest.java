package ec.coop.auth.integracion;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Acceso de invitado habilitado: solo lectura, sin contraseña, sesión corta y registrado en la bitácora. */
@SpringBootTest(properties = {
        "auth.admin.contrasena-inicial=" + InvitadoIntegracionTest.ADMIN_TEMPORAL,
        "auth.invitado.habilitado=true",
        "auth.invitado.sesion-ttl=20m"
})
@AutoConfigureMockMvc
@Testcontainers
class InvitadoIntegracionTest {

    static final String ADMIN_TEMPORAL = "inicio-temporal-de-prueba";
    static final String ADMIN_DEFINITIVA = "faro del puerto al amanecer";

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @Autowired MockMvc mvc;
    @Autowired JwtDecoder decoder;

    @Test
    void elFrontendPuedeSaberQueElBotonEstaDisponible() throws Exception {
        mvc.perform(get("/api/auth/invitado")).andExpect(status().isOk()).andExpect(jsonPath("$.habilitado").value(true));
    }

    @Test
    void elInvitadoEntraSinContrasenaConRolDeSoloLecturaYSesionCorta() throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/invitado")).andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.usuario").value("invitado"))
                .andExpect(jsonPath("$.usuario.roles[0]").value("INVITADO"))
                .andExpect(jsonPath("$.usuario.debeCambiarContrasena").value(false))
                .andReturn();
        String token = JsonPath.read(r.getResponse().getContentAsString(), "$.accessToken");
        assertEquals(List.of("INVITADO"), decoder.decode(token).getClaimAsStringList("roles"));

        // La sesión dura lo configurado (20 min) y la renovación no la extiende
        String expira = JsonPath.read(r.getResponse().getContentAsString(), "$.sesionExpiraEn");
        assertTrue(java.time.Instant.parse(expira).isBefore(java.time.Instant.now().plusSeconds(21 * 60)));
        assertTrue(java.time.Instant.parse(expira).isAfter(java.time.Instant.now().plusSeconds(19 * 60)));
        Cookie c = r.getResponse().getCookie("sb_sesion");
        assertNotNull(c);
        MvcResult renovada = mvc.perform(post("/api/auth/refresh").header("X-Requested-With", "XMLHttpRequest").cookie(c))
                .andExpect(status().isOk()).andReturn();
        String expiraTras = JsonPath.read(renovada.getResponse().getContentAsString(), "$.sesionExpiraEn");
        // la base guarda microsegundos: se compara con tolerancia
        assertTrue(java.time.Duration.between(java.time.Instant.parse(expira), java.time.Instant.parse(expiraTras)).abs()
                .compareTo(java.time.Duration.ofMillis(1)) < 0);
    }

    @Test
    void elInvitadoNoAdministraNiCambiaContrasenaNiVeLaBitacora() throws Exception {
        String token = tokenInvitado();
        mvc.perform(get("/api/usuarios").with(bearer(token))).andExpect(status().isForbidden());
        mvc.perform(get("/api/accesos").with(bearer(token))).andExpect(status().isForbidden());
        mvc.perform(put("/api/auth/contrasena").with(bearer(token)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actual\":\"cualquiera\",\"nueva\":\"una frase larga y distinta 42\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.detail").value(containsString("invitado")));
    }

    @Test
    void noSePuedeIngresarComoInvitadoEscribiendoCredenciales() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"invitado\",\"contrasena\":\"invitado\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void cadaIngresoDeInvitadoQuedaEnLaBitacora() throws Exception {
        tokenInvitado();
        mvc.perform(get("/api/accesos").param("tipo", "INGRESO_INVITADO").with(bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].usuario").value("invitado"));
    }

    // ---------- Ayudas ----------

    private String tokenInvitado() throws Exception {
        MvcResult r = mvc.perform(post("/api/auth/invitado")).andExpect(status().isOk()).andReturn();
        return JsonPath.read(r.getResponse().getContentAsString(), "$.accessToken");
    }

    private String tokenAdmin() throws Exception {
        MvcResult r = login("admin", ADMIN_DEFINITIVA);
        if (r.getResponse().getStatus() == 200) return JsonPath.read(r.getResponse().getContentAsString(), "$.accessToken");
        MvcResult temporal = login("admin", ADMIN_TEMPORAL);
        String t = JsonPath.read(temporal.getResponse().getContentAsString(), "$.accessToken");
        MvcResult cambio = mvc.perform(put("/api/auth/contrasena").with(bearer(t)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"actual\":\"%s\",\"nueva\":\"%s\"}".formatted(ADMIN_TEMPORAL, ADMIN_DEFINITIVA)))
                .andExpect(status().isOk()).andReturn();
        return JsonPath.read(cambio.getResponse().getContentAsString(), "$.accessToken");
    }

    private MvcResult login(String usuario, String contrasena) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"usuario\":\"%s\",\"contrasena\":\"%s\"}".formatted(usuario, contrasena))).andReturn();
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor bearer(String token) {
        return req -> { req.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token); return req; };
    }
}

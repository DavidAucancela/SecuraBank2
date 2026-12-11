package ec.coop.auth.integracion;

import com.jayway.jsonpath.JsonPath;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Flujos completos con MySQL real y el reloj controlado: primer ingreso, rotación y reutilización del token
 * de renovación, bloqueo por intentos, clientes de servicio y reglas de administración.
 */
@SpringBootTest(properties = {
        "auth.admin.contrasena-inicial=" + AuthIntegracionTest.ADMIN_TEMPORAL,
        "auth.clientes[0].id=servicio-creditos",
        "auth.clientes[0].secreto=" + AuthIntegracionTest.SECRETO_CLIENTE,
        "auth.clientes[0].roles=SISTEMA",
        "auth.gracia-renovacion=10s"
})
@AutoConfigureMockMvc
@Testcontainers
@Import(AuthIntegracionTest.Config.class)
class AuthIntegracionTest {

    // Valores solo de prueba
    static final String ADMIN_TEMPORAL = "inicio-temporal-de-prueba";
    static final String ADMIN_DEFINITIVA = "faro del puerto al amanecer";
    static final String DEFINITIVA = "lluvia de marzo en el valle";
    static final String SECRETO_CLIENTE = "secreto-de-prueba-del-cliente";

    @Container
    @ServiceConnection
    static MySQLContainer mysql = new MySQLContainer("mysql:8.4");

    @TestConfiguration
    static class Config {
        @Bean @Primary RelojPrueba relojPrueba() { return new RelojPrueba(); }
    }

    @Autowired MockMvc mvc;
    @Autowired RelojPrueba reloj;
    @Autowired JwtDecoder decoder;
    @Autowired ec.coop.auth.sesion.SesionesAbiertas sesionesAbiertas;
    @Autowired ec.coop.auth.sesion.SesionTokenRepository tokens;

    // ---------- Primer ingreso ----------

    @Test
    void conContrasenaTemporalSoloSePuedeCambiarla() throws Exception {
        String usuario = nuevoNombre();
        String temporal = crearUsuario(usuario, "ASESOR");

        MvcResult ingreso = ingresar(usuario, temporal).andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.debeCambiarContrasena").value(true)).andReturn();
        Jwt limitado = decoder.decode(token(ingreso));
        assertEquals(List.of(), limitado.getClaimAsStringList("roles"));
        assertEquals(Boolean.TRUE, limitado.getClaim("cambio_pendiente"));

        String cookie = ingreso.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(cookie, allOf(containsString("HttpOnly"), containsString("Secure"),
                containsString("SameSite=Strict"), containsString("Path=/api/auth")));

        mvc.perform(get("/api/auth/yo").with(bearer(token(ingreso)))).andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario").value(usuario));

        mvc.perform(put("/api/auth/contrasena").with(bearer(token(ingreso))).contentType(MediaType.APPLICATION_JSON)
                        .content(json("actual", temporal, "nueva", "corta")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.nueva").value(containsString("12")));

        MvcResult cambio = cambiar(token(ingreso), temporal, DEFINITIVA).andExpect(status().isOk()).andReturn();
        assertEquals(List.of("ASESOR"), decoder.decode(token(cambio)).getClaimAsStringList("roles"));

        // El cambio cierra las sesiones anteriores
        renovar(sesion(ingreso)).andExpect(status().isUnauthorized());
        renovar(sesion(cambio)).andExpect(status().isOk());
    }

    // ---------- Invitado ----------

    @Test
    void elAccesoDeInvitadoEstaApagadoPorDefecto() throws Exception {
        mvc.perform(get("/api/auth/invitado")).andExpect(status().isOk()).andExpect(jsonPath("$.habilitado").value(false));
        mvc.perform(post("/api/auth/invitado")).andExpect(status().isNotFound());
    }

    // ---------- Renovación ----------

    @Test
    void cadaRenovacionRotaElTokenYReutilizarloCierraLaSesion() throws Exception {
        String usuario = nuevoNombre();
        MvcResult inicio = usuarioListo(usuario, "ASESOR");
        Cookie c1 = sesion(inicio);

        MvcResult r2 = renovar(c1).andExpect(status().isOk()).andReturn();
        Cookie c2 = sesion(r2);
        assertNotEquals(c1.getValue(), c2.getValue());

        // Dos pestañas renuevan a la vez con la misma cookie: dentro del margen no es robo
        reloj.avanzar(Duration.ofSeconds(5));
        renovar(c1).andExpect(status().isOk());

        // Pasado el margen, reutilizar c1 revoca toda la familia, incluida c2
        reloj.avanzar(Duration.ofSeconds(20));
        renovar(c1).andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));
        renovar(c2).andExpect(status().isUnauthorized());

        mvc.perform(get("/api/accesos").param("usuario", usuario).param("tipo", "SESION_REUTILIZADA")
                        .with(bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void renovarExigeLaCabeceraAjaxYUnaCookie() throws Exception {
        mvc.perform(post("/api/auth/refresh")).andExpect(status().isForbidden());
        mvc.perform(post("/api/auth/refresh").header("X-Requested-With", "XMLHttpRequest"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.title").value("Sesión expirada"));
    }

    @Test
    void salirRevocaLaSesionYBorraLaCookie() throws Exception {
        MvcResult inicio = usuarioListo(nuevoNombre(), "ASESOR");
        mvc.perform(post("/api/auth/logout").header("X-Requested-With", "XMLHttpRequest").cookie(sesion(inicio)))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));
        renovar(sesion(inicio)).andExpect(status().isUnauthorized());
    }

    // ---------- Credenciales y bloqueo ----------

    @Test
    void usuarioInexistenteYContrasenaIncorrectaResponden401Igual() throws Exception {
        String usuario = nuevoNombre();
        usuarioListo(usuario, "ASESOR");
        String a = ingresar("no-existe-" + usuario, DEFINITIVA).andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String b = ingresar(usuario, "otra contraseña cualquiera").andExpect(status().isUnauthorized())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertEquals(a, b);
    }

    @Test
    void cincoFallosBloqueanQuinceMinutosAunqueLuegoAcierte() throws Exception {
        String usuario = nuevoNombre();
        usuarioListo(usuario, "ASESOR");
        for (int i = 1; i <= 4; i++) ingresar(usuario, "intento equivocado " + i).andExpect(status().isUnauthorized());
        ingresar(usuario, "intento equivocado 5").andExpect(status().isLocked())
                .andExpect(jsonPath("$.minutos").value(15));
        ingresar(usuario, DEFINITIVA).andExpect(status().isLocked());

        reloj.avanzar(Duration.ofMinutes(16));
        ingresar(usuario, DEFINITIVA).andExpect(status().isOk());
    }

    @Test
    void unAdministradorPuedeDesbloquear() throws Exception {
        String usuario = nuevoNombre();
        usuarioListo(usuario, "ASESOR");
        for (int i = 1; i <= 5; i++) ingresar(usuario, "intento equivocado " + i);
        ingresar(usuario, DEFINITIVA).andExpect(status().isLocked());

        mvc.perform(patch("/api/usuarios/{id}/desbloquear", idDe(usuario)).with(bearer(tokenAdmin())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.bloqueadoHasta").doesNotExist());
        ingresar(usuario, DEFINITIVA).andExpect(status().isOk());
    }

    // ---------- Administración ----------

    @Test
    void unAsesorNoAdministraUsuariosNiVeLaBitacora() throws Exception {
        String token = token(usuarioListo(nuevoNombre(), "ASESOR"));
        mvc.perform(get("/api/usuarios").with(bearer(token))).andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON));
        mvc.perform(get("/api/accesos").with(bearer(token))).andExpect(status().isForbidden());
        mvc.perform(get("/api/usuarios")).andExpect(status().isUnauthorized());
    }

    @Test
    void inactivarUnUsuarioCierraSusSesiones() throws Exception {
        String usuario = nuevoNombre();
        MvcResult inicio = usuarioListo(usuario, "ASESOR");
        mvc.perform(patch("/api/usuarios/{id}/inactivar", idDe(usuario)).with(bearer(tokenAdmin())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.activo").value(false));
        renovar(sesion(inicio)).andExpect(status().isUnauthorized());
        ingresar(usuario, DEFINITIVA).andExpect(status().isUnauthorized());
    }

    @Test
    void elAdministradorNoPuedeQuitarseElRolNiInactivarse() throws Exception {
        String token = tokenAdmin();
        Long id = idDe("admin");
        mvc.perform(put("/api/usuarios/{id}", id).with(bearer(token)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\":\"Administrador\",\"roles\":[\"ASESOR\"]}"))
                .andExpect(status().isUnprocessableContent());
        mvc.perform(patch("/api/usuarios/{id}/inactivar", id).with(bearer(token)))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void elNombreDeUsuarioNoSeRepite() throws Exception {
        String usuario = nuevoNombre();
        crearUsuario(usuario, "ASESOR");
        mvc.perform(post("/api/usuarios").with(bearer(tokenAdmin())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"" + usuario.toUpperCase() + "\",\"nombre\":\"Otra\",\"roles\":[\"ASESOR\"]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errores.usuario").exists());
    }

    // ---------- Clientes de servicio ----------

    @Test
    void unClienteDeServicioObtieneUnTokenSistemaFirmadoConLaClavePublicada() throws Exception {
        String cuerpo = mvc.perform(post("/oauth2/token").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .header(HttpHeaders.AUTHORIZATION, basic("servicio-creditos", SECRETO_CLIENTE))
                        .content("grant_type=client_credentials"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token_type").value("Bearer"))
                .andReturn().getResponse().getContentAsString();
        Jwt jwt = decoder.decode(JsonPath.read(cuerpo, "$.access_token"));
        assertEquals(List.of("SISTEMA"), jwt.getClaimAsStringList("roles"));
        assertEquals("servicio-creditos", jwt.getSubject());

        String kid = jwt.getHeaders().get("kid").toString();
        mvc.perform(get("/.well-known/jwks.json"))
                .andExpect(jsonPath("$.keys[0].kid").value(kid))
                .andExpect(jsonPath("$.keys[0].d").doesNotExist()); // nunca la parte privada

        mvc.perform(post("/oauth2/token").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .header(HttpHeaders.AUTHORIZATION, basic("servicio-creditos", "otro"))
                        .content("grant_type=client_credentials"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("invalid_client"));
    }

    @Test
    void unTokenDeSistemaNoAdministraUsuarios() throws Exception {
        String cuerpo = mvc.perform(post("/oauth2/token").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                        .header(HttpHeaders.AUTHORIZATION, basic("servicio-creditos", SECRETO_CLIENTE))
                        .content("grant_type=client_credentials"))
                .andReturn().getResponse().getContentAsString();
        mvc.perform(get("/api/usuarios").with(bearer(JsonPath.read(cuerpo, "$.access_token"))))
                .andExpect(status().isForbidden());
    }

    // ---------- Cambio de contraseña ----------

    @Test
    void equivocarseEnLaContrasenaActualCuentaComoIntentoYAlQuintoBloqueaYCierraLasSesiones() throws Exception {
        String usuario = nuevoNombre();
        MvcResult listo = usuarioListo(usuario, "ASESOR");
        String token = token(listo);

        for (int quedan = 4; quedan >= 1; quedan--) {
            cambiar(token, "no-es-la-actual", "otra frase bastante larga").andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errores.actual").value(containsString(quedan == 1 ? "1 intento" : quedan + " intentos")));
        }
        cambiar(token, "no-es-la-actual", "otra frase bastante larga").andExpect(status().isLocked())
                .andExpect(jsonPath("$.minutos").value(15));

        // Bloqueada: se cerraron sus sesiones y ni siquiera con la contraseña correcta puede cambiarla ni ingresar
        renovar(sesion(listo)).andExpect(status().isUnauthorized());
        cambiar(token, DEFINITIVA, "otra frase bastante larga").andExpect(status().isLocked());
        ingresar(usuario, DEFINITIVA).andExpect(status().isLocked());

        mvc.perform(get("/api/accesos").param("usuario", usuario).param("tipo", "CAMBIO_CONTRASENA_FALLIDO")
                        .with(bearer(tokenAdmin())))
                .andExpect(jsonPath("$.page.totalElements").value(4));
    }

    @Test
    void laPoliticaDeContrasenaSePublicaParaElFrontend() throws Exception {
        mvc.perform(get("/api/auth/politica-contrasena")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/politica-contrasena").with(bearer(tokenAdmin())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minimo").value(12))
                .andExpect(jsonPath("$.minimoDistintos").value(5))
                .andExpect(jsonPath("$.previsibles", hasItem("cooperativa")));
    }

    // ---------- Sesiones abiertas ----------

    @Test
    void elUsuarioVeSusSesionesYCierraLasDeOtrosEquipos() throws Exception {
        String usuario = nuevoNombre();
        MvcResult equipoA = usuarioListo(usuario, "ASESOR");
        MvcResult equipoB = ingresar(usuario, DEFINITIVA).andExpect(status().isOk()).andReturn();
        String tokenB = token(equipoB);
        String sidA = decoder.decode(token(equipoA)).getClaimAsString("sid");
        String sidB = decoder.decode(tokenB).getClaimAsString("sid");
        assertNotEquals(sidA, sidB);

        mvc.perform(get("/api/auth/sesiones").with(bearer(tokenB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(sidB))
                .andExpect(jsonPath("$[0].actual").value(true))
                .andExpect(jsonPath("$[1].actual").value(false));

        // La de este equipo se cierra con "Cerrar sesión", no desde aquí
        mvc.perform(delete("/api/auth/sesiones/" + sidB).with(bearer(tokenB))).andExpect(status().isUnprocessableContent());
        // Nadie cierra sesiones ajenas
        String otro = token(usuarioListo(nuevoNombre(), "ASESOR"));
        mvc.perform(delete("/api/auth/sesiones/" + sidA).with(bearer(otro))).andExpect(status().isNotFound());

        mvc.perform(delete("/api/auth/sesiones/" + sidA).with(bearer(tokenB))).andExpect(status().isNoContent());
        renovar(sesion(equipoA)).andExpect(status().isUnauthorized());

        MvcResult equipoC = ingresar(usuario, DEFINITIVA).andExpect(status().isOk()).andReturn();
        mvc.perform(delete("/api/auth/sesiones").with(bearer(tokenB)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.cerradas").value(1));
        renovar(sesion(equipoC)).andExpect(status().isUnauthorized());
        renovar(sesion(equipoB)).andExpect(status().isOk());
    }

    @Test
    void laLimpiezaBorraLasSesionesVencidasHaceMasDeUnaSemana() throws Exception {
        MvcResult listo = usuarioListo(nuevoNombre(), "ASESOR");
        reloj.avanzar(Duration.ofDays(9));
        sesionesAbiertas.limpiar();
        assertEquals(0, tokens.findAll().stream().filter(t -> t.getExpiraEn().isBefore(reloj.instant().minus(Duration.ofDays(7)))).count());
        renovar(sesion(listo)).andExpect(status().isUnauthorized());
    }

    // ---------- Ayudas ----------

    /** Ingresa como el administrador inicial; la primera vez cambia su contraseña temporal. */
    private String tokenAdmin() throws Exception {
        MvcResult r = ingresar("admin", ADMIN_DEFINITIVA).andReturn();
        if (r.getResponse().getStatus() == 200) return token(r);
        MvcResult temporal = ingresar("admin", ADMIN_TEMPORAL).andExpect(status().isOk()).andReturn();
        return token(cambiar(token(temporal), ADMIN_TEMPORAL, ADMIN_DEFINITIVA).andExpect(status().isOk()).andReturn());
    }

    private String crearUsuario(String usuario, String rol) throws Exception {
        String cuerpo = mvc.perform(post("/api/usuarios").with(bearer(tokenAdmin())).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usuario\":\"%s\",\"nombre\":\"Persona %s\",\"roles\":[\"%s\"]}".formatted(usuario, usuario, rol)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(cuerpo, "$.contrasenaTemporal");
    }

    /** Usuario creado, con la contraseña ya cambiada a DEFINITIVA. Devuelve la respuesta del cambio (token y cookie). */
    private MvcResult usuarioListo(String usuario, String rol) throws Exception {
        String temporal = crearUsuario(usuario, rol);
        MvcResult ingreso = ingresar(usuario, temporal).andExpect(status().isOk()).andReturn();
        return cambiar(token(ingreso), temporal, DEFINITIVA).andExpect(status().isOk()).andReturn();
    }

    private Long idDe(String usuario) throws Exception {
        String cuerpo = mvc.perform(get("/api/usuarios").param("texto", usuario).with(bearer(tokenAdmin())))
                .andReturn().getResponse().getContentAsString();
        List<Integer> ids = JsonPath.read(cuerpo, "$.content[?(@.usuario == '" + usuario + "')].id");
        return ids.getFirst().longValue();
    }

    private org.springframework.test.web.servlet.ResultActions ingresar(String usuario, String contrasena) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json("usuario", usuario, "contrasena", contrasena)));
    }

    private org.springframework.test.web.servlet.ResultActions cambiar(String token, String actual, String nueva) throws Exception {
        return mvc.perform(put("/api/auth/contrasena").with(bearer(token)).contentType(MediaType.APPLICATION_JSON)
                .content(json("actual", actual, "nueva", nueva)));
    }

    private org.springframework.test.web.servlet.ResultActions renovar(Cookie cookie) throws Exception {
        return mvc.perform(post("/api/auth/refresh").header("X-Requested-With", "XMLHttpRequest").cookie(cookie));
    }

    private static String token(MvcResult r) throws Exception {
        return JsonPath.read(r.getResponse().getContentAsString(), "$.accessToken");
    }

    private static Cookie sesion(MvcResult r) {
        Cookie c = r.getResponse().getCookie("sb_sesion");
        assertNotNull(c, "la respuesta no trae la cookie de sesión");
        return c;
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor bearer(String token) {
        return req -> { req.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token); return req; };
    }

    private static String basic(String id, String secreto) {
        return "Basic " + Base64.getEncoder().encodeToString((id + ":" + secreto).getBytes(StandardCharsets.UTF_8));
    }

    private static String json(String k1, String v1, String k2, String v2) {
        return "{\"%s\":\"%s\",\"%s\":\"%s\"}".formatted(k1, v1, k2, v2);
    }

    private static String nuevoNombre() {
        return "u" + UUID.randomUUID().toString().substring(0, 8);
    }

}

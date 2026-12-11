package ec.coop.socios.auditoria;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutorDeLaOperacionTest {

    private final AutorDeLaOperacion auditor = new AutorDeLaOperacion();

    @AfterEach
    void limpiar() {
        SecurityContextHolder.clearContext();
        RequestContextHolder.resetRequestAttributes();
    }

    private void como(String sub, String rol, String cabeceraActor) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(sub, "n/a", AuthorityUtils.createAuthorityList("ROLE_" + rol)));
        var req = new MockHttpServletRequest();
        if (cabeceraActor != null) req.addHeader(AutorDeLaOperacion.CABECERA_ACTOR, cabeceraActor);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
    }

    @Test
    void unaPersonaQuedaRegistradaConSuUsuario() {
        como("asesor1", "ASESOR", null);
        assertEquals("asesor1", auditor.getCurrentAuditor().orElseThrow());
    }

    @Test
    void unaPersonaNoPuedeHacerseDarPorOtraConLaCabecera() {
        como("asesor1", "ASESOR", "admin");
        assertEquals("asesor1", auditor.getCurrentAuditor().orElseThrow());
    }

    @Test
    void elServicioDeCreditosActuaANombreDeLaPersona() {
        como("servicio-creditos", "SISTEMA", "asesor1");
        assertEquals("asesor1", auditor.getCurrentAuditor().orElseThrow());
    }

    @Test
    void unaCabeceraConFormatoInvalidoSeIgnora() {
        como("servicio-creditos", "SISTEMA", "asesor1'; drop table socio;--");
        assertEquals("servicio-creditos", auditor.getCurrentAuditor().orElseThrow());
    }

    @Test
    void sinPeticionNiCabeceraElAutorEsElServicio() {
        como("servicio-creditos", "SISTEMA", null);
        RequestContextHolder.resetRequestAttributes();   // p. ej. el reconciliador
        assertEquals("servicio-creditos", auditor.getCurrentAuditor().orElseThrow());
    }

    @Test
    void sinAutenticacionNoHayAutor() {
        assertTrue(auditor.getCurrentAuditor().isEmpty());
    }
}

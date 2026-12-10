package ec.coop.creditos.seguridad;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class TokenSistemaTest {

    static final String TOKEN_URI = "http://auth/oauth2/token";

    final AtomicReference<Instant> ahora = new AtomicReference<>(Instant.parse("2026-12-10T15:00:00Z"));
    final Clock reloj = new Clock() {
        @Override public Instant instant() { return ahora.get(); }
        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId z) { return this; }
    };

    MockRestServiceServer auth;
    TokenSistema tokenSistema;

    @BeforeEach
    void preparar() {
        var builder = RestClient.builder();
        auth = MockRestServiceServer.bindTo(builder).build();
        tokenSistema = new TokenSistema(builder, TOKEN_URI, "servicio-creditos", "secreto", reloj);
    }

    private void esperaToken(String valor, int segundos) {
        String basic = "Basic " + Base64.getEncoder().encodeToString("servicio-creditos:secreto".getBytes());
        auth.expect(once(), requestTo(TOKEN_URI))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, basic))
                .andExpect(content().string("grant_type=client_credentials"))
                .andRespond(withSuccess("{\"access_token\":\"%s\",\"token_type\":\"Bearer\",\"expires_in\":%d}"
                        .formatted(valor, segundos), MediaType.APPLICATION_JSON));
    }

    @Test
    void reutilizaElTokenHastaTreintaSegundosAntesDeQueVenza() {
        // Solo dos pedidos a servicio-auth en total (el servidor simulado falla si hay un tercero)
        esperaToken("t1", 300);
        esperaToken("t2", 300);
        assertEquals("t1", tokenSistema.vigente());
        ahora.set(ahora.get().plus(Duration.ofSeconds(269)));
        assertEquals("t1", tokenSistema.vigente(), "a 31 s de vencer se reutiliza");
        ahora.set(ahora.get().plus(Duration.ofSeconds(2)));
        assertEquals("t2", tokenSistema.vigente(), "a 29 s de vencer se renueva");
        auth.verify();
    }

    @Test
    void anteUn401PideOtroTokenYReintentaUnaVez() {
        var builder = RestClient.builder().requestInterceptor(tokenSistema);
        var socios = MockRestServiceServer.bindTo(builder).build();
        RestClient cliente = builder.build();

        esperaToken("viejo", 300);
        esperaToken("nuevo", 300);
        socios.expect(once(), requestTo("http://socios/api/socios/1"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer viejo"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        socios.expect(once(), requestTo("http://socios/api/socios/1"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer nuevo"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        cliente.get().uri("http://socios/api/socios/1").retrieve().toBodilessEntity();
        socios.verify();
        auth.verify();
    }
}

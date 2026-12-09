package ec.coop.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.UnknownHostException;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;

class ErrorServicioHandlerTest {

    @Test
    void servicioInalcanzableEs503AunqueVengaEnvuelto() {
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ErrorServicioHandler.clasificar(new ConnectException()));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                ErrorServicioHandler.clasificar(new RuntimeException(new NoRouteToHostException())));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ErrorServicioHandler.clasificar(new UnknownHostException()));
    }

    @Test
    void tiempoAgotadoEs504() {
        assertEquals(HttpStatus.GATEWAY_TIMEOUT, ErrorServicioHandler.clasificar(new TimeoutException()));
        assertEquals(HttpStatus.GATEWAY_TIMEOUT, ErrorServicioHandler.clasificar(
                new org.springframework.web.server.ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT)));
    }

    @Test
    void otrosErroresSiguenAlManejadorPorDefecto() {
        assertNull(ErrorServicioHandler.clasificar(new IllegalStateException()));
    }
}

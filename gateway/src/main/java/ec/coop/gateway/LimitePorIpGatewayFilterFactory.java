package ec.coop.gateway;

import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import java.net.InetSocketAddress;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Filtro "LimitePorIp": como máximo {@code maximo} peticiones por IP en cada ventana fija de
 * {@code ventanaSegundos}; las demás reciben 429 con Retry-After. En memoria: con varias instancias del
 * gateway cada una cuenta por separado (para eso habría que usar Redis con RequestRateLimiter).
 */
@Component
public class LimitePorIpGatewayFilterFactory extends AbstractGatewayFilterFactory<LimitePorIpGatewayFilterFactory.Config> {

    private static final int MAXIMO_IPS = 10_000;

    public static class Config {
        private int maximo = 10;
        private int ventanaSegundos = 60;

        public int getMaximo() { return maximo; }
        public void setMaximo(int maximo) { this.maximo = maximo; }
        public int getVentanaSegundos() { return ventanaSegundos; }
        public void setVentanaSegundos(int ventanaSegundos) { this.ventanaSegundos = ventanaSegundos; }
    }

    private record Ventana(long inicio, AtomicInteger cuenta) {}

    private final Map<String, Ventana> ventanas = new ConcurrentHashMap<>();

    public LimitePorIpGatewayFilterFactory() {
        super(Config.class);
    }

    @Override
    public GatewayFilter apply(Config config) {
        long ventanaMs = config.getVentanaSegundos() * 1000L;
        return (exchange, chain) -> {
            long ahora = System.currentTimeMillis();
            Ventana v = ventanas.compute(ip(exchange), (ip, actual) ->
                    actual == null || ahora - actual.inicio() >= ventanaMs ? new Ventana(ahora, new AtomicInteger()) : actual);
            if (v.cuenta().incrementAndGet() <= config.getMaximo()) {
                if (ventanas.size() > MAXIMO_IPS) ventanas.values().removeIf(x -> ahora - x.inicio() >= ventanaMs);
                return chain.filter(exchange);
            }
            long segundos = Math.max(1, (v.inicio() + ventanaMs - ahora + 999) / 1000);
            return Problemas.escribir(exchange, HttpStatus.TOO_MANY_REQUESTS, "Demasiados intentos",
                    "Demasiados intentos de ingreso desde esta red. Espere " + segundos + " segundos.",
                    h -> h.set(HttpHeaders.RETRY_AFTER, String.valueOf(segundos)));
        };
    }

    /** Dirección de la conexión, no X-Forwarded-For (lo puede escribir el cliente). Detrás de un balanceador, ver README. */
    private static String ip(ServerWebExchange exchange) {
        InetSocketAddress remota = exchange.getRequest().getRemoteAddress();
        return remota == null || remota.getAddress() == null ? "desconocida" : remota.getAddress().getHostAddress();
    }
}

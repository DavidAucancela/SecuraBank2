package ec.coop.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.support.ipresolver.XForwardedRemoteAddressResolver;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

import java.net.InetSocketAddress;

/**
 * La IP del cliente. Con conexión directa es la de la conexión. Detrás de un proxy o balanceador (Railway, por ejemplo)
 * la conexión es la del proxy y todos los clientes parecerían uno solo: con {@code gateway.saltos-proxy=N} se toma la
 * entrada N contando desde la derecha de {@code X-Forwarded-For}, que es la que agregó el último proxy de confianza
 * (lo que el cliente escriba a la izquierda no cuenta). No se activa por defecto: sin proxy, esa cabecera sería falsificable.
 */
@Component
public class IpDeCliente {

    private final int saltos;

    public IpDeCliente(@Value("${gateway.saltos-proxy:0}") int saltos) {
        this.saltos = saltos;
    }

    public boolean detrasDeProxy() {
        return saltos > 0;
    }

    public String de(ServerWebExchange exchange) {
        InetSocketAddress direccion = detrasDeProxy()
                ? XForwardedRemoteAddressResolver.maxTrustedIndex(saltos).resolve(exchange)
                : exchange.getRequest().getRemoteAddress();
        return direccion == null || direccion.getAddress() == null ? "desconocida" : direccion.getAddress().getHostAddress();
    }
}

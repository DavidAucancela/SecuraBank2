package ec.coop.gateway;

import org.springframework.cloud.gateway.filter.headers.HttpHeadersFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;

/**
 * Detrás de un proxy, deja en {@code X-Forwarded-For} solo la IP real del cliente (la de {@link IpDeCliente}) para que los
 * servicios, que toman la última entrada, la registren en la bitácora en lugar de la del proxy. Corre después del filtro
 * estándar de SCG, que agrega la dirección de la conexión (la del proxy).
 */
@Component
public class ReenvioIpCliente implements HttpHeadersFilter, Ordered {

    private final IpDeCliente ip;

    public ReenvioIpCliente(IpDeCliente ip) {
        this.ip = ip;
    }

    @Override
    public HttpHeaders filter(HttpHeaders entrada, ServerWebExchange exchange) {
        if (!ip.detrasDeProxy()) return entrada;
        HttpHeaders salida = new HttpHeaders();
        salida.putAll(entrada);
        salida.set("X-Forwarded-For", ip.de(exchange));
        return salida;
    }

    @Override
    public boolean supports(Type tipo) {
        return tipo == Type.REQUEST;
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE - 100;
    }
}

package ec.coop.auth.common;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;

/**
 * IP y navegador de quien hace la petición, para la bitácora.
 * El gateway agrega la IP real al final de X-Forwarded-For; las anteriores las pudo escribir el cliente,
 * así que se toma la última. Solo es fiable porque el servicio no está expuesto fuera de la red interna.
 */
public record ClienteHttp(String ip, String agente) {

    public static ClienteHttp de(HttpServletRequest req) {
        String reenviada = req.getHeader("X-Forwarded-For");
        String ip = req.getRemoteAddr();
        if (reenviada != null && !reenviada.isBlank()) {
            String[] partes = reenviada.split(",");
            ip = partes[partes.length - 1].trim();
        }
        String agente = req.getHeader(HttpHeaders.USER_AGENT);
        return new ClienteHttp(recortar(ip, 45), recortar(agente, 255));
    }

    private static String recortar(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}

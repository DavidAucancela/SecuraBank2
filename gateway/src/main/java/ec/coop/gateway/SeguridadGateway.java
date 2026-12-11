package ec.coop.gateway;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;

/**
 * Primera barrera: /api exige un JWT válido (firma, vigencia, emisor y audiencia), salvo ingresar,
 * renovar y salir. Los permisos por rol los decide cada servicio, que vuelve a validar el token.
 */
@Configuration
@EnableWebFluxSecurity
public class SeguridadGateway {

    @Bean
    SecurityWebFilterChain seguridad(ServerHttpSecurity http) {
        ServerAuthenticationEntryPoint noAutenticado = (exchange, ex) -> Problemas.escribir(exchange,
                HttpStatus.UNAUTHORIZED, "No autenticado", "Falta el token de acceso o no es válido; ingrese de nuevo",
                h -> h.set(HttpHeaders.WWW_AUTHENTICATE, "Bearer"));
        ServerAccessDeniedHandler denegado = (exchange, ex) -> Problemas.escribir(exchange,
                HttpStatus.FORBIDDEN, "Acceso denegado", "No tiene permiso para esta operación", h -> { });

        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable) // el token viaja en Authorization; la cookie de sesión es SameSite=Strict
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .authorizeExchange(a -> a
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh", "/api/auth/logout",
                                "/api/auth/invitado").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/auth/invitado").permitAll()
                        .pathMatchers("/swagger-ui.html", "/swagger-ui/**", "/webjars/**", "/v3/api-docs/**",
                                "/docs/*/v3/api-docs/**", "/actuator/health/**", "/actuator/info").permitAll()
                        .pathMatchers("/actuator/**").hasRole("ADMIN")
                        .pathMatchers("/api/**").authenticated()
                        // Lo que cuelga de /docs (salvo la especificación, permitida arriba) nunca se atiende
                        .pathMatchers("/docs/**").denyAll()
                        // El frontend (archivos estáticos y el fallback de la SPA) es público: no contiene datos
                        .pathMatchers(HttpMethod.GET, "/**").permitAll()
                        .anyExchange().denyAll())
                .oauth2ResourceServer(o -> o
                        .jwt(j -> j.jwtAuthenticationConverter(new ReactiveJwtAuthenticationConverterAdapter(conversor())))
                        .authenticationEntryPoint(noAutenticado)
                        .accessDeniedHandler(denegado))
                .exceptionHandling(e -> e.authenticationEntryPoint(noAutenticado).accessDeniedHandler(denegado))
                .build();
    }

    private static JwtAuthenticationConverter conversor() {
        var roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("ROLE_");
        var conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(roles);
        return conversor;
    }
}

package ec.coop.auth.config;

import ec.coop.auth.common.ProblemasSeguridad;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.DelegatingPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;

import java.util.Map;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    /**
     * Sin sesión de servidor: cada petición trae su token de acceso. CSRF no aplica a los endpoints con Bearer;
     * los que leen la cookie de sesión (renovar, salir) exigen además X-Requested-With y la cookie es SameSite=Strict.
     */
    @Bean
    SecurityFilterChain seguridad(HttpSecurity http, ProblemasSeguridad problemas,
                                  JwtAuthenticationConverter conversor) throws Exception {
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.POST, "/api/auth/login", "/api/auth/refresh", "/api/auth/logout",
                                "/api/auth/invitado", "/oauth2/token").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/invitado").permitAll()
                        .requestMatchers("/.well-known/jwks.json", "/error", "/actuator/health/**", "/actuator/info",
                                "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // Accesibles también con la contraseña temporal (token sin roles)
                        .requestMatchers("/api/auth/yo", "/api/auth/contrasena", "/api/auth/politica-contrasena",
                                "/api/auth/sesiones", "/api/auth/sesiones/**").authenticated()
                        .requestMatchers("/api/usuarios/**", "/api/accesos/**").hasRole("ADMIN")
                        .anyRequest().denyAll())
                .oauth2ResourceServer(o -> o
                        .jwt(j -> j.jwtAuthenticationConverter(conversor))
                        .authenticationEntryPoint(problemas)
                        .accessDeniedHandler(problemas))
                .exceptionHandling(e -> e.authenticationEntryPoint(problemas).accessDeniedHandler(problemas))
                .build();
    }

    /** Argon2id con los parámetros recomendados por Spring Security; el prefijo {argon2} permite migrar de algoritmo. */
    @Bean
    PasswordEncoder passwordEncoder() {
        return new DelegatingPasswordEncoder("argon2",
                Map.of("argon2", Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8()));
    }

    @Bean
    JwtEncoder jwtEncoder(ClavesJwt claves) {
        return new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(claves.clave())));
    }

    /** Valida los tokens propios (firma, vigencia, emisor y audiencia) sin pedir el JWKS por red. */
    @Bean
    JwtDecoder jwtDecoder(ClavesJwt claves, AuthProperties props) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(claves.publica())
                .signatureAlgorithm(SignatureAlgorithm.RS256).build();
        OAuth2TokenValidator<Jwt> audiencia = new JwtClaimValidator<java.util.List<String>>(
                JwtClaimNames.AUD, aud -> aud != null && aud.contains(props.audiencia()));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(props.emisor()), audiencia));
        return decoder;
    }

    /** Claim "roles" → ROLE_ADMIN, ROLE_ASESOR...; el nombre del principal es "sub" (el usuario). */
    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        var roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName("roles");
        roles.setAuthorityPrefix("ROLE_");
        var conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(roles);
        return conversor;
    }
}

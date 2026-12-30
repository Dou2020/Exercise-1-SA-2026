package gt.edu.cunoc.academic.configuration;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.DelegatingJwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

import gt.edu.cunoc.academic.identity.domain.Permission;
import gt.edu.cunoc.academic.identity.domain.Role;

/**
 * Servidor de recursos sin estado: {@code POST /api/auth/login} emite un JWT (HS256, firmado con {@code JWT_SECRET}) y
 * cada petición lo presenta en {@code Authorization: Bearer}. La API lo valida sola (firma, vigencia y emisor), sin
 * sesiones ni cookies, así que no aplica CSRF.
 *
 * <p>Las rutas públicas son solo el inicio de sesión, la documentación y {@code /actuator/health}. Las escrituras
 * exigen un <b>permiso</b> ({@code hasAuthority}); las consultas, uno de los dos roles; cualquier otra ruta, un token
 * válido.
 *
 * <p>Los 401 y 403 que detecta la cadena de filtros, antes de llegar a un controlador, se entregan al
 * {@code HandlerExceptionResolver} de Spring MVC: así también los arma {@code GlobalExceptionHandler}, con el mismo
 * formato Problem Details que el resto de errores.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfiguration {

    /** Claim con el rol de la cuenta: {@code ["COORDINATOR"]} se convierte en la autoridad {@code ROLE_COORDINATOR}. */
    public static final String CLAIM_ROLES = "roles";

    /** Claim con los permisos del rol: {@code ["courses:write"]} se convierte en la autoridad {@code courses:write}. */
    public static final String CLAIM_PERMISSIONS = "permissions";

    @Bean
    SecurityFilterChain apiSecurity(HttpSecurity http, JwtAuthenticationConverter authorities,
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) throws Exception {
        AuthenticationEntryPoint unauthenticated = (request, response, ex) ->
                resolver.resolveException(request, response, null, ex);
        AccessDeniedHandler forbidden = (request, response, ex) ->
                resolver.resolveException(request, response, null, ex);

        http.csrf(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(access -> access
                        // Públicas: el inicio de sesión, la documentación, la salud y la página de error de Spring
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs",
                                "/v3/api-docs/**", "/openapi.yaml").permitAll()
                        // Salud: la consultan Docker y los monitores, sin token. Es lo único de Actuator que se expone
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers("/error").permitAll()
                        // Escrituras: por permiso, no por rol
                        .requestMatchers(HttpMethod.POST, "/api/courses")
                                .hasAuthority(Permission.COURSES_WRITE.value())
                        .requestMatchers(HttpMethod.POST, "/api/students")
                                .hasAuthority(Permission.STUDENTS_WRITE.value())
                        .requestMatchers(HttpMethod.POST, "/api/students/*/courses")
                                .hasAuthority(Permission.ENROLLMENTS_WRITE.value())
                        // Consultas: cualquiera de los dos roles del personal
                        .requestMatchers(HttpMethod.GET, "/api/students/*/courses", "/api/courses/*/students")
                                .hasAnyRole(Role.COORDINATOR.name(), Role.ASSISTANT.name())
                        .anyRequest().authenticated())
                .oauth2ResourceServer(resource -> resource
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(authorities))
                        .authenticationEntryPoint(unauthenticated)
                        .accessDeniedHandler(forbidden))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(unauthenticated)
                        .accessDeniedHandler(forbidden));
        return http.build();
    }

    /**
     * Junta las autoridades de dos claims: {@code roles} con el prefijo {@code ROLE_} (lo que comprueba
     * {@code hasRole}) y {@code permissions} tal cual (lo que comprueba {@code hasAuthority("courses:write")}).
     */
    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter roles = new JwtGrantedAuthoritiesConverter();
        roles.setAuthoritiesClaimName(CLAIM_ROLES);
        roles.setAuthorityPrefix("ROLE_");
        JwtGrantedAuthoritiesConverter permissions = new JwtGrantedAuthoritiesConverter();
        permissions.setAuthoritiesClaimName(CLAIM_PERMISSIONS);
        permissions.setAuthorityPrefix("");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(new DelegatingJwtGrantedAuthoritiesConverter(roles, permissions));
        return converter;
    }

    @Bean
    JwtEncoder jwtEncoder(JwtProperties jwt) {
        return NimbusJwtEncoder.withSecretKey(jwt.key()).algorithm(MacAlgorithm.HS256).build();
    }

    /** Valida la firma (HS256 con la misma clave), la vigencia ({@code exp} y {@code nbf}) y el emisor. */
    @Bean
    JwtDecoder jwtDecoder(JwtProperties jwt) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwt.key()).macAlgorithm(MacAlgorithm.HS256).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(JwtProperties.ISSUER));
        return decoder;
    }
}

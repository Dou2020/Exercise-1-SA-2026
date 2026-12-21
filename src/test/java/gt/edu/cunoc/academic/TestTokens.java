package gt.edu.cunoc.academic;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.util.ArrayList;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import gt.edu.cunoc.academic.identity.domain.Permission;
import gt.edu.cunoc.academic.identity.domain.Role;

/**
 * Tokens simulados (spring-security-test): la petición llega autenticada sin firmar un JWT real. Las autoridades salen
 * de {@link Role#permissions()}, igual que en {@code JwtTokenIssuer}, así que las pruebas siguen el mapeo real.
 */
public final class TestTokens {

    private TestTokens() {
    }

    /** Coordinador: {@code ROLE_COORDINATOR} y todos los permisos. */
    public static RequestPostProcessor coordinator() {
        return withRole(Role.COORDINATOR);
    }

    /** Asistente: {@code ROLE_ASSISTANT}, sin {@code courses:write}. */
    public static RequestPostProcessor assistant() {
        return withRole(Role.ASSISTANT);
    }

    /** Solo el rol, sin ningún permiso: sirve para mostrar que las escrituras se deciden por permiso. */
    public static RequestPostProcessor roleOnly(Role role) {
        return jwt().jwt(token -> token.subject("solo-rol.prueba"))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    /** Un token válido sin rol ni permisos. */
    public static RequestPostProcessor noAuthorities() {
        return jwt().jwt(token -> token.subject("sin-autoridades.prueba")).authorities(List.of());
    }

    private static RequestPostProcessor withRole(Role role) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + role.name()));
        for (Permission permission : role.permissions()) {
            authorities.add(new SimpleGrantedAuthority(permission.value()));
        }
        return jwt().jwt(token -> token.subject(role.name().toLowerCase() + ".prueba")).authorities(authorities);
    }
}

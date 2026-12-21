package gt.edu.cunoc.academic.identity.infrastructure.security;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import gt.edu.cunoc.academic.configuration.JwtProperties;
import gt.edu.cunoc.academic.configuration.SecurityConfiguration;
import gt.edu.cunoc.academic.identity.application.port.out.ITokenIssuer;
import gt.edu.cunoc.academic.identity.application.port.out.IssuedToken;
import gt.edu.cunoc.academic.identity.domain.AppUser;
import gt.edu.cunoc.academic.identity.domain.Permission;

/**
 * Emite un JWT firmado con HMAC (HS256): {@code iss}, {@code sub} (usuario), {@code iat}, {@code exp}, el rol en
 * {@code roles} y sus permisos en {@code permissions}. Quien valida el token necesita la misma clave, no esta clase.
 */
@Component
class JwtTokenIssuer implements ITokenIssuer {

    private final JwtEncoder encoder;
    private final JwtProperties settings;
    private final Clock clock;

    JwtTokenIssuer(JwtEncoder encoder, JwtProperties settings, Clock clock) {
        this.encoder = encoder;
        this.settings = settings;
        this.clock = clock;
    }

    @Override
    public IssuedToken issue(AppUser user) {
        Instant now = clock.instant();
        List<String> permissions = user.role().permissions().stream().map(Permission::value).sorted().toList();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(JwtProperties.ISSUER)
                .subject(user.username())
                .issuedAt(now)
                .expiresAt(now.plus(settings.ttl()))
                .claim(SecurityConfiguration.CLAIM_ROLES, List.of(user.role().name()))
                .claim(SecurityConfiguration.CLAIM_PERMISSIONS, permissions)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(token, settings.ttl());
    }
}

package com.abug.cart.infrastructure.configuration;

import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Component;

/** Verifies Identity access tokens locally using its rotating public JWKS. */
@Component
public class CustomJwtDecoder implements JwtDecoder {
    private static final Duration CLOCK_SKEW = Duration.ofSeconds(60);
    private final NimbusJwtDecoder delegate;

    public CustomJwtDecoder(
            @Value("${jwt.jwks-uri:http://localhost:8080/identity/oauth2/jwks}") String jwksUri,
            @Value("${jwt.issuer:abug.com}") String issuer,
            @Value("${jwt.audience:order-system}") String audience) {
        delegate = NimbusJwtDecoder.withJwkSetUri(jwksUri)
                .jwsAlgorithm(SignatureAlgorithm.RS256).build();
        delegate.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(CLOCK_SKEW), new JwtIssuerValidator(issuer),
                jwt -> validateAccessClaims(jwt, audience)));
    }

    private static OAuth2TokenValidatorResult validateAccessClaims(Jwt jwt, String audience) {
        Object subject = jwt.getClaims().get("sub");
        Object id = jwt.getClaims().get("jti");
        Object scope = jwt.getClaims().get("scope");
        Instant issuedAt = jwt.getIssuedAt();
        Instant expiresAt = jwt.getExpiresAt();
        // Identity uses a string scope for access authorities, not a separate token type.
        if (!(subject instanceof String sub) || sub.isBlank()
                || !(id instanceof String jti) || jti.isBlank()
                || !(scope instanceof String)
                || issuedAt == null || expiresAt == null
                || issuedAt.isAfter(Instant.now().plus(CLOCK_SKEW))
                || !expiresAt.isAfter(issuedAt)
                || jwt.getAudience() == null || !jwt.getAudience().contains(audience)) {
            return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "Invalid access token claims", null));
        }
        return OAuth2TokenValidatorResult.success();
    }

    @Override
    public Jwt decode(String token) throws JwtException {
        return delegate.decode(token);
    }
}

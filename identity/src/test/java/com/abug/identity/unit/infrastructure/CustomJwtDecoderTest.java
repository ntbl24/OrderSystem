package com.abug.identity.unit.infrastructure;

import com.abug.identity.infrastructure.configuration.CustomJwtDecoder;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;

import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CustomJwtDecoderTest {
    private static final String SIGNER_KEY = "identity-unit-test-signing-key-not-for-production-0123456789-abcdef";
    private final CustomJwtDecoder decoder = new CustomJwtDecoder();

    @Test
    void decode_whenTokenValidJwt_shouldReturnSpringJwtWithClaims() throws Exception {
        // Given
        Instant issuedAt = Instant.parse("2026-01-01T00:00:00Z");
        Instant expiresAt = Instant.parse("2026-01-01T01:00:00Z");
        SignedJWT signedJWT = new SignedJWT(
                new JWSHeader(JWSAlgorithm.HS512),
                new JWTClaimsSet.Builder()
                        .subject("user-123")
                        .issuer("abug.com")
                        .issueTime(Date.from(issuedAt))
                        .expirationTime(Date.from(expiresAt))
                        .claim("scope", "ROLE_USER")
                        .build());
        signedJWT.sign(new MACSigner(SIGNER_KEY));

        // When
        Jwt decoded = decoder.decode(signedJWT.serialize());

        // Then
        assertThat(decoded.getSubject()).isEqualTo("user-123");
        assertThat(decoded.getIssuedAt()).isEqualTo(issuedAt);
        assertThat(decoded.getExpiresAt()).isEqualTo(expiresAt);
        assertThat(decoded.getClaimAsString("scope")).isEqualTo("ROLE_USER");
    }

    @Test
    void decode_whenTokenMalformed_shouldThrowJwtException() {
        // When / Then
        assertThatThrownBy(() -> decoder.decode("malformed-token"))
                .isInstanceOf(JwtException.class)
                .hasMessage("Invalid token");
    }
}


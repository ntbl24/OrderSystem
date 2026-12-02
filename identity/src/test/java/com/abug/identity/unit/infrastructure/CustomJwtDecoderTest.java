package com.abug.identity.unit.infrastructure;

import com.abug.identity.application.usecase.interfaces.JwtServiceInterface;
import com.abug.identity.infrastructure.configuration.CustomJwtDecoder;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.JwtException;

import java.text.ParseException;
import java.time.Instant;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class CustomJwtDecoderTest {
    private final JwtServiceInterface service = mock(JwtServiceInterface.class);
    private final CustomJwtDecoder decoder = new CustomJwtDecoder(service);

    @Test
    void decode_shouldDelegateToAccessVerificationBeforeReturningClaims() throws Exception {
        Instant issuedAt = Instant.parse("2026-01-01T00:00:00Z");
        SignedJWT verified = new SignedJWT(new JWSHeader(JWSAlgorithm.RS256),
                new JWTClaimsSet.Builder().subject("user-123").issueTime(Date.from(issuedAt))
                        .expirationTime(Date.from(issuedAt.plusSeconds(3600))).claim("scope", "ROLE_USER").build());
        when(service.verifyToken("verified-token", false)).thenReturn(verified);
        var decoded = decoder.decode("verified-token");
        assertThat(decoded.getSubject()).isEqualTo("user-123");
        assertThat(decoded.getIssuedAt()).isEqualTo(issuedAt);
        assertThat(decoded.getClaimAsString("scope")).isEqualTo("ROLE_USER");
        verify(service).verifyToken("verified-token", false);
    }

    @Test
    void decode_whenVerificationFails_shouldThrowJwtException() throws Exception {
        when(service.verifyToken("malformed-token", false)).thenThrow(new ParseException("Invalid", 0));
        assertThatThrownBy(() -> decoder.decode("malformed-token"))
                .isInstanceOf(JwtException.class).hasMessage("Invalid token");
    }
}

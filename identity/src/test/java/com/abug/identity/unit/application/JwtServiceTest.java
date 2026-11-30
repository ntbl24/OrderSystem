package com.abug.identity.unit.application;

import com.abug.identity.IdentityFixtures;
import com.abug.identity.application.port.out.InvalidatedTokenRepository;
import com.abug.identity.application.usecase.JwtScopeBuilder;
import com.abug.identity.application.usecase.JwtService;
import com.abug.identity.common.exception.AppException;
import com.abug.identity.common.exception.ErrorCode;
import com.abug.identity.domain.User;
import com.abug.identity.infrastructure.configuration.JwtProperties;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.text.ParseException;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class JwtServiceTest {
    private static final String SIGNER_KEY = "identity-unit-test-signing-key-not-for-production-0123456789-abcdef";
    private static final String OTHER_KEY = "different-unit-test-signing-key-not-for-production-0123456789-abcdef";
    private static final String TOKEN_ID = "jwt-id-123";

    @Mock
    private InvalidatedTokenRepository invalidatedTokenRepository;

    private JwtService jwtService;
    private User user;

    @BeforeEach
    void setUp() {
        jwtService = new JwtService(
                invalidatedTokenRepository,
                new JwtScopeBuilder(),
                new JwtProperties(SIGNER_KEY, 3600L, 7200L));
        user = IdentityFixtures.aUser();
    }

    @Test
    void generateToken_whenUserValid_shouldSignTokenWithSubjectIssuerJtiAndScopes() throws Exception {
        // When
        String token = jwtService.generateToken(user);

        // Then
        SignedJWT parsed = SignedJWT.parse(token);
        assertThat(parsed.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.HS512);
        assertThat(parsed.verify(new MACVerifier(SIGNER_KEY))).isTrue();
        assertThat(parsed.getJWTClaimsSet().getSubject()).isEqualTo(user.getId().toString());
        assertThat(parsed.getJWTClaimsSet().getIssuer()).isEqualTo("abug.com");
        assertThat(UUID.fromString(parsed.getJWTClaimsSet().getJWTID())).isNotNull();
        assertThat(parsed.getJWTClaimsSet().getStringClaim("scope").split(" "))
                .containsExactlyInAnyOrder("ROLE_USER", "READ_PROFILE");
        assertThat(parsed.getJWTClaimsSet().getExpirationTime())
                .isAfter(parsed.getJWTClaimsSet().getIssueTime());
        verifyNoInteractions(invalidatedTokenRepository);
    }

    @Test
    void verifyToken_whenAccessTokenValidAndNotRevoked_shouldReturnSignedJwt() throws Exception {
        // Given
        Instant now = Instant.now();
        String token = createToken(now.minusSeconds(60), now.plusSeconds(3600), SIGNER_KEY);
        when(invalidatedTokenRepository.existsById(TOKEN_ID)).thenReturn(false);

        // When
        SignedJWT verified = jwtService.verifyToken(token, false);

        // Then
        assertThat(verified.getJWTClaimsSet().getJWTID()).isEqualTo(TOKEN_ID);
        assertThat(verified.getJWTClaimsSet().getSubject()).isEqualTo(user.getId().toString());
        verify(invalidatedTokenRepository).existsById(TOKEN_ID);
    }

    @Test
    void verifyToken_whenSignatureInvalid_shouldThrowUnauthenticated() throws Exception {
        // Given
        Instant now = Instant.now();
        String token = createToken(now.minusSeconds(60), now.plusSeconds(3600), OTHER_KEY);

        // When / Then
        assertThatThrownBy(() -> jwtService.verifyToken(token, false))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHENTICATED));
        verifyNoInteractions(invalidatedTokenRepository);
    }

    @Test
    void verifyToken_whenAccessTokenExpired_shouldThrowUnauthenticated() throws Exception {
        // Given
        Instant past = Instant.parse("2020-01-01T00:00:00Z");
        String token = createToken(past, past.plusSeconds(60), SIGNER_KEY);

        // When / Then
        assertThatThrownBy(() -> jwtService.verifyToken(token, false))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHENTICATED));
        verifyNoInteractions(invalidatedTokenRepository);
    }

    @Test
    void verifyToken_whenRefreshTokenWithinRefreshWindow_shouldAcceptEvenIfAccessExpired() throws Exception {
        // Given
        Instant issuedAt = Instant.now().minusSeconds(4000);
        Instant accessExpiredAt = issuedAt.plusSeconds(3600);
        String token = createToken(issuedAt, accessExpiredAt, SIGNER_KEY);
        when(invalidatedTokenRepository.existsById(TOKEN_ID)).thenReturn(false);

        // When
        SignedJWT verified = jwtService.verifyToken(token, true);

        // Then
        assertThat(verified.getJWTClaimsSet().getJWTID()).isEqualTo(TOKEN_ID);
    }

    @Test
    void verifyToken_whenRefreshWindowExpired_shouldThrowUnauthenticated() throws Exception {
        // Given
        Instant issuedAt = Instant.now().minusSeconds(8000);
        String token = createToken(issuedAt, Instant.now().plusSeconds(3600), SIGNER_KEY);

        // When / Then
        assertThatThrownBy(() -> jwtService.verifyToken(token, true))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHENTICATED));
        verifyNoInteractions(invalidatedTokenRepository);
    }

    @Test
    void verifyToken_whenTokenRevoked_shouldThrowUnauthenticated() throws Exception {
        // Given
        Instant now = Instant.now();
        String token = createToken(now.minusSeconds(60), now.plusSeconds(3600), SIGNER_KEY);
        when(invalidatedTokenRepository.existsById(TOKEN_ID)).thenReturn(true);

        // When / Then
        assertThatThrownBy(() -> jwtService.verifyToken(token, false))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHENTICATED));
    }

    @Test
    void verifyToken_whenTokenMalformed_shouldThrowParseException() {
        // When / Then
        assertThatThrownBy(() -> jwtService.verifyToken("not-a-jwt", false))
                .isInstanceOf(ParseException.class);
        verifyNoInteractions(invalidatedTokenRepository);
    }

    private String createToken(Instant issuedAt, Instant expiresAt, String signerKey) throws Exception {
        SignedJWT jwt = new SignedJWT(
                new JWSHeader(JWSAlgorithm.HS512),
                new JWTClaimsSet.Builder()
                        .subject(user.getId().toString())
                        .issuer("abug.com")
                        .issueTime(Date.from(issuedAt))
                        .expirationTime(Date.from(expiresAt))
                        .jwtID(TOKEN_ID)
                        .build());
        jwt.sign(new MACSigner(signerKey));
        return jwt.serialize();
    }
}


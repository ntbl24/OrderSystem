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
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.abug.identity.infrastructure.configuration.JwtKeyProvider;
import static org.mockito.Mockito.mock;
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
    private RSAKey key;
    private RSAKey otherKey;
    private User user;

    @BeforeEach
    void setUp() throws Exception {
        key = new RSAKeyGenerator(2048).keyID("identity-test").generate();
        otherKey = new RSAKeyGenerator(2048).generate();
        JwtKeyProvider provider = mock(JwtKeyProvider.class);
        org.mockito.Mockito.lenient().when(provider.signingKey()).thenReturn(key);
        jwtService = new JwtService(
                invalidatedTokenRepository,
                new JwtScopeBuilder(),
                new JwtProperties(null, null, "identity-test", "abug.com", "order-system", 3600L, 7200L), provider);
        user = IdentityFixtures.aUser();
    }

    @Test
    void generateToken_whenUserValid_shouldSignTokenWithSubjectIssuerJtiAndScopes() throws Exception {
        // When
        String token = jwtService.generateToken(user);

        // Then
        SignedJWT parsed = SignedJWT.parse(token);
        assertThat(parsed.getHeader().getAlgorithm()).isEqualTo(JWSAlgorithm.RS256);
        assertThat(parsed.verify(new RSASSAVerifier(key.toRSAPublicKey()))).isTrue();
        assertThat(parsed.getJWTClaimsSet().getSubject()).isEqualTo(user.getId().toString());
        assertThat(parsed.getJWTClaimsSet().getIssuer()).isEqualTo("abug.com");
        assertThat(parsed.getJWTClaimsSet().getAudience()).containsExactly("order-system");
        assertThat(parsed.getHeader().getKeyID()).isEqualTo("identity-test");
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

    @Test
    void verifyToken_whenHs512TokenSupplied_shouldRejectLegacyAlgorithm() throws Exception {
        SignedJWT token = new SignedJWT(new JWSHeader(JWSAlgorithm.HS512),
                new JWTClaimsSet.Builder().subject(user.getId().toString()).build());
        token.sign(new com.nimbusds.jose.crypto.MACSigner(SIGNER_KEY));
        assertThatThrownBy(() -> jwtService.verifyToken(token.serialize(), false)).isInstanceOf(AppException.class);
        verifyNoInteractions(invalidatedTokenRepository);
    }

    @Test
    void verifyToken_whenTrustOrRequiredClaimsInvalid_shouldRejectBeforeRevocationLookup() throws Exception {
        Instant now = Instant.now();
        JWTClaimsSet valid = SignedJWT.parse(createToken(now.minusSeconds(60), now.plusSeconds(3600), SIGNER_KEY))
                .getJWTClaimsSet();
        for (JWTClaimsSet claims : java.util.List.of(
                new JWTClaimsSet.Builder(valid).issuer("untrusted.example").build(),
                new JWTClaimsSet.Builder(valid).audience("another-service").build(),
                new JWTClaimsSet.Builder(valid).subject(null).build(),
                new JWTClaimsSet.Builder(valid).subject("not-a-uuid").build(),
                new JWTClaimsSet.Builder(valid).jwtID(null).build(),
                new JWTClaimsSet.Builder(valid).issueTime(null).build(),
                new JWTClaimsSet.Builder(valid).expirationTime(null).build(),
                new JWTClaimsSet.Builder(valid).claim("scope", null).build(),
                new JWTClaimsSet.Builder(valid).issueTime(Date.from(now.plusSeconds(60))).build(),
                new JWTClaimsSet.Builder(valid).notBeforeTime(Date.from(now.plusSeconds(60))).build())) {
            SignedJWT token = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("identity-test").build(), claims);
            token.sign(new RSASSASigner(key));
            assertThatThrownBy(() -> jwtService.verifyToken(token.serialize(), false)).isInstanceOf(AppException.class);
            assertThatThrownBy(() -> jwtService.verifyToken(token.serialize(), true)).isInstanceOf(AppException.class);
        }
        verifyNoInteractions(invalidatedTokenRepository);
    }

    @Test
    void verifyToken_whenKidUnknown_shouldReject() throws Exception {
        var claims = SignedJWT.parse(createToken(Instant.now().minusSeconds(60), Instant.now().plusSeconds(3600), SIGNER_KEY)).getJWTClaimsSet();
        SignedJWT token = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("unknown").build(), claims);
        token.sign(new RSASSASigner(key));
        assertThatThrownBy(() -> jwtService.verifyToken(token.serialize(), false)).isInstanceOf(AppException.class);
        verifyNoInteractions(invalidatedTokenRepository);
    }

    private String createToken(Instant issuedAt, Instant expiresAt, String signerKey) throws Exception {
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("identity-test").build(),
                new JWTClaimsSet.Builder()
                        .subject(user.getId().toString())
                        .issuer("abug.com")
                        .audience("order-system")
                        .claim("scope", "ROLE_USER")
                        .issueTime(Date.from(issuedAt))
                        .expirationTime(Date.from(expiresAt))
                        .jwtID(TOKEN_ID)
                        .build());
        jwt.sign(new RSASSASigner(SIGNER_KEY.equals(signerKey) ? key : otherKey));
        return jwt.serialize();
    }
}


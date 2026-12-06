package com.abug.cart.common.configuration;

import com.abug.cart.infrastructure.configuration.CustomJwtDecoder;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.*;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.*;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.oauth2.jwt.JwtException;
import static org.junit.jupiter.api.Assertions.*;

class CustomJwtDecoderTest {
    private static RSAKey key;
    private static HttpServer server;
    private CustomJwtDecoder decoder;

    @BeforeAll
    static void startJwks() throws Exception {
        key = new RSAKeyGenerator(2048).keyID("identity-key").generate();
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/jwks", exchange -> {
            byte[] body = new JWKSet(key.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        server.start();
    }

    @AfterAll
    static void stopJwks() { if (server != null) server.stop(0); }

    @BeforeEach
    void setUp() {
        decoder = new CustomJwtDecoder("http://localhost:" + server.getAddress().getPort() + "/jwks",
                "abug.com", "order-system");
    }

    private JWTClaimsSet.Builder claims() {
        return new JWTClaimsSet.Builder().issuer("abug.com").audience("order-system")
                .subject("buyer-123").jwtID("access-123").claim("scope", "ROLE_USER product:read")
                .issueTime(Date.from(Instant.now().minusSeconds(10)))
                .expirationTime(Date.from(Instant.now().plusSeconds(300)));
    }

    private String sign(JWTClaimsSet claims, RSAKey signingKey, JWSAlgorithm algorithm) throws Exception {
        SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(algorithm).keyID(signingKey.getKeyID()).build(), claims);
        jwt.sign(new RSASSASigner(signingKey));
        return jwt.serialize();
    }

    @Test
    void acceptsSignedAccessTokenAndPreservesScope() throws Exception {
        var jwt = decoder.decode(sign(claims().build(), key, JWSAlgorithm.RS256));
        assertEquals("buyer-123", jwt.getSubject());
        assertEquals("ROLE_USER product:read", jwt.getClaimAsString("scope"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"sub", "iat", "exp", "jti", "scope", "aud", "iss"})
    void rejectsMissingRequiredClaim(String claim) throws Exception {
        assertThrows(JwtException.class, () -> decoder.decode(sign(claims().claim(claim, null).build(), key, JWSAlgorithm.RS256)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"sub", "jti"})
    void rejectsBlankIdentifier(String claim) throws Exception {
        assertThrows(JwtException.class, () -> decoder.decode(sign(claims().claim(claim, " ").build(), key, JWSAlgorithm.RS256)));
    }

    @Test
    void rejectsWrongIssuer() throws Exception {
        assertThrows(JwtException.class, () -> decoder.decode(sign(claims().issuer("untrusted").build(), key, JWSAlgorithm.RS256)));
    }

    @Test
    void rejectsWrongAudience() throws Exception {
        assertThrows(JwtException.class, () -> decoder.decode(sign(claims().audience("another-system").build(), key, JWSAlgorithm.RS256)));
    }

    @Test
    void rejectsExpiredToken() throws Exception {
        var claims = claims().issueTime(Date.from(Instant.now().minusSeconds(600)))
                .expirationTime(Date.from(Instant.now().minusSeconds(120))).build();
        assertThrows(JwtException.class, () -> decoder.decode(sign(claims, key, JWSAlgorithm.RS256)));
    }

    @Test
    void rejectsFutureIssuedAt() throws Exception {
        var claims = claims().issueTime(Date.from(Instant.now().plusSeconds(120))).build();
        assertThrows(JwtException.class, () -> decoder.decode(sign(claims, key, JWSAlgorithm.RS256)));
    }

    @Test
    void rejectsNonStringScope() throws Exception {
        assertThrows(JwtException.class, () -> decoder.decode(sign(claims().claim("scope", 123).build(), key, JWSAlgorithm.RS256)));
    }

    @Test
    void rejectsWrongSignature() throws Exception {
        RSAKey attacker = new RSAKeyGenerator(2048).keyID("identity-key").generate();
        assertThrows(JwtException.class, () -> decoder.decode(sign(claims().build(), attacker, JWSAlgorithm.RS256)));
    }

    @Test
    void rejectsOtherRsaAlgorithm() throws Exception {
        assertThrows(JwtException.class, () -> decoder.decode(sign(claims().build(), key, JWSAlgorithm.RS512)));
    }

    @Test
    void rejectsMalformedToken() {
        assertThrows(JwtException.class, () -> decoder.decode("not-a-jwt"));
    }
}

package com.abug.gateway.common.configuration;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpMethod;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.WebFilterChainProxy;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityConfigTest {
    private Jwt.Builder validToken() {
        return Jwt.withTokenValue("signed-access-token").header("alg", "RS256")
                .issuer("abug.com").audience(List.of("order-system"))
                .subject("customer-42").claim("jti", "access-42").claim("scope", "USER")
                .issuedAt(Instant.parse("2026-01-01T00:00:00Z"))
                .expiresAt(Instant.parse("2099-01-01T01:00:00Z"));
    }

    @Test
    void acceptsRequiredClaimsWithoutInventingTokenType() {
        assertThat(SecurityConfig.requiredClaims("order-system").validate(validToken().build()).hasErrors()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"exp", "iat", "sub", "jti", "scope"})
    void rejectsMissingRequiredClaim(String claim) {
        var token = validToken().claims(claims -> claims.remove(claim)).build();
        assertThat(SecurityConfig.requiredClaims("order-system").validate(token).hasErrors()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"sub", "jti", "scope"})
    void rejectsBlankRequiredClaim(String claim) {
        var token = validToken().claim(claim, " ").build();
        assertThat(SecurityConfig.requiredClaims("order-system").validate(token).hasErrors()).isTrue();
    }

    @Test
    void rejectsWrongAudience() {
        assertThat(SecurityConfig.requiredClaims("another-system").validate(validToken().build()).hasErrors()).isTrue();
    }

    @Test
    void rejectsExpiredTokenAndWrongIssuer() {
        var validator = JwtValidators.createDefaultWithIssuer("abug.com");
        assertThat(validator.validate(validToken().expiresAt(Instant.parse("2026-01-01T01:00:00Z")).build()).hasErrors()).isTrue();
        assertThat(validator.validate(validToken().issuer("untrusted.example").build()).hasErrors()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/identity/auth/token", "/identity/auth/refresh", "/identity/auth/logout",
            "/identity/auth/introspect", "/identity/users/registration",
            "/identity/oauth2/jwks", "/file/media/download/avatar", "/catalog/v3/api-docs",
            "/catalog/v3/api-docs/swagger-config", "/catalog/swagger-ui/index.html", "/catalog/swagger-ui.html",
            "/inventory/v3/api-docs", "/inventory/v3/api-docs/swagger-config",
            "/inventory/swagger-ui/index.html", "/inventory/swagger-ui.html"})
    void publicRoutesDoNotNeedAuthentication(String path) {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.method(HttpMethod.POST, "/api/v1" + path));
        var reached = new AtomicBoolean();
        security().filter(exchange, ignored -> { reached.set(true); return Mono.empty(); }).block();
        assertThat(reached).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/identity/auth/admin", "/api/v1/order/orders", "/unknown", "/actuator/health"})
    void protectsEveryOtherRouteWithApi401(String path) {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get(path));
        security().filter(exchange, ignored -> Mono.error(new AssertionError("Must not reach downstream"))).block();
        assertThat(exchange.getResponse().getStatusCode().value()).isEqualTo(401);
        assertThat(exchange.getResponse().getBodyAsString().block())
                .contains("\"code\":1401", "\"message\":\"Unauthenticated\"");
    }

    @Test
    void validBearerAuthenticatesProtectedRoute() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/order/orders")
                .header("Authorization", "Bearer signed-access-token"));
        var reached = new AtomicBoolean();
        security().filter(exchange, ignored -> { reached.set(true); return Mono.empty(); }).block();
        assertThat(reached).isTrue();
    }

    @Test
    void invalidBearerUsesApi401() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/order/orders")
                .header("Authorization", "Bearer invalid"));
        security().filter(exchange, ignored -> Mono.error(new AssertionError("Must not reach downstream"))).block();
        assertThat(exchange.getResponse().getStatusCode().value()).isEqualTo(401);
        assertThat(exchange.getResponse().getBodyAsString().block()).contains("\"code\":1401");
    }

    @Test
    void verifiesRs256LocallyCachesJwksAndRejectsRs512() throws Exception {
        var key = new com.nimbusds.jose.jwk.gen.RSAKeyGenerator(2048).keyID("identity-key").generate();
        var requests = new java.util.concurrent.atomic.AtomicInteger();
        var server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/identity/oauth2/jwks", exchange -> {
            requests.incrementAndGet();
            byte[] body = new com.nimbusds.jose.jwk.JWKSet(key.toPublicJWK()).toString()
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, body.length);
            try (var output = exchange.getResponseBody()) { output.write(body); }
        });
        server.start();
        try {
            var decoder = new SecurityConfig().jwtDecoder("abug.com", "order-system",
                    "http://127.0.0.1:" + server.getAddress().getPort() + "/identity/oauth2/jwks");
            var claims = new com.nimbusds.jwt.JWTClaimsSet.Builder().issuer("abug.com")
                    .audience("order-system").subject("customer-42").jwtID("access-42")
                    .claim("scope", "USER").issueTime(java.util.Date.from(Instant.parse("2026-01-01T00:00:00Z")))
                    .expirationTime(java.util.Date.from(Instant.parse("2099-01-01T01:00:00Z"))).build();
            var token = new com.nimbusds.jwt.SignedJWT(new com.nimbusds.jose.JWSHeader.Builder(
                    com.nimbusds.jose.JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), claims);
            token.sign(new com.nimbusds.jose.crypto.RSASSASigner(key));
            assertThat(decoder.decode(token.serialize()).block().getSubject()).isEqualTo("customer-42");
            assertThat(decoder.decode(token.serialize()).block().getSubject()).isEqualTo("customer-42");
            assertThat(requests.get()).isEqualTo(1);
            var wrongAlgorithm = new com.nimbusds.jwt.SignedJWT(new com.nimbusds.jose.JWSHeader.Builder(
                    com.nimbusds.jose.JWSAlgorithm.RS512).keyID(key.getKeyID()).build(), claims);
            wrongAlgorithm.sign(new com.nimbusds.jose.crypto.RSASSASigner(key));
            reactor.test.StepVerifier.create(decoder.decode(wrongAlgorithm.serialize()))
                    .expectError(org.springframework.security.oauth2.jwt.JwtException.class).verify();
        } finally {
            server.stop(0);
        }
    }

    private WebFilterChainProxy security() {
        ReactiveJwtDecoder decoder = token -> token.equals("signed-access-token") ? Mono.just(validToken().build())
                : Mono.error(new org.springframework.security.oauth2.jwt.BadJwtException("Invalid signature"));
        return new WebFilterChainProxy(new SecurityConfig().securityWebFilterChain(ServerHttpSecurity.http(),
                decoder, new AuthenticationFilter(new ObjectMapper()), "/api/v1"));
    }
}

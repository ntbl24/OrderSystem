package com.abug.gateway.common.configuration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.context.NoOpServerSecurityContextRepository;

import java.util.List;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {
    @Bean
    ReactiveJwtDecoder jwtDecoder(@Value("${jwt.issuer}") String issuer,
                                  @Value("${jwt.audience}") String audience,
                                  @Value("${jwt.jwks-uri}") String jwksUri) {
        var decoder = NimbusReactiveJwtDecoder.withJwkSetUri(jwksUri)
                .jwsAlgorithm(SignatureAlgorithm.RS256).build();
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                JwtValidators.createDefaultWithIssuer(issuer), requiredClaims(audience)));
        return decoder;
    }

    static OAuth2TokenValidator<Jwt> requiredClaims(String audience) {
        return jwt -> {
            boolean valid = jwt.getExpiresAt() != null && jwt.getIssuedAt() != null
                    && jwt.getAudience().contains(audience)
                    && List.of("sub", "jti", "scope").stream().allMatch(name -> {
                        Object value = jwt.getClaims().get(name);
                        return value instanceof String text && !text.isBlank();
                    });
            return valid ? OAuth2TokenValidatorResult.success()
                    : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token",
                    "Missing required claims or invalid audience", null));
        };
    }

    @Bean
    SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http,
                                                 ReactiveJwtDecoder decoder,
                                                 AuthenticationFilter entryPoint,
                                                 @Value("${app.api-prefix}") String prefix) {
        return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                .securityContextRepository(NoOpServerSecurityContextRepository.getInstance())
                .exceptionHandling(errors -> errors.authenticationEntryPoint(entryPoint))
                .authorizeExchange(exchange -> exchange
                        .pathMatchers(HttpMethod.POST, prefix + "/identity/auth/token",
                                prefix + "/identity/auth/introspect", prefix + "/identity/auth/refresh",
                                prefix + "/identity/auth/logout", prefix + "/identity/users/registration",
                                prefix + "/notification/email/send").permitAll()
                        .pathMatchers(prefix + "/identity/oauth2/jwks", prefix + "/file/media/download/**",
                                prefix + "/*/v3/api-docs", prefix + "/*/v3/api-docs/**",
                                prefix + "/*/swagger-ui/**", prefix + "/*/swagger-ui.html").permitAll()
                        .anyExchange().authenticated())
                .oauth2ResourceServer(resource -> resource
                        .authenticationEntryPoint(entryPoint).jwt(jwt -> jwt.jwtDecoder(decoder)))
                .build();
    }
}

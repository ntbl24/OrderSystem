package com.abug.identity.infrastructure.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        String privateKeyLocation,
        String publicKeyLocation,
        String keyId,
        String issuer,
        String audience,
        long validDuration,
        long refreshDuration
) {
    public JwtProperties {
        if (keyId == null || keyId.isBlank() || issuer == null || issuer.isBlank()
                || audience == null || audience.isBlank() || validDuration <= 0 || refreshDuration <= 0) {
            throw new IllegalArgumentException("JWT key id, issuer, audience and positive durations are required");
        }
    }
}

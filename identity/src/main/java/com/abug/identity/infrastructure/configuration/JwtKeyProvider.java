package com.abug.identity.infrastructure.configuration;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import org.springframework.core.io.ResourceLoader;
import org.springframework.security.converter.RsaKeyConverters;
import org.springframework.stereotype.Component;

import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Map;
import java.util.List;

@Component
public class JwtKeyProvider {
    private final RSAKey key;

    public JwtKeyProvider(JwtProperties properties, ResourceLoader resources) {
        // External PKCS#8 private PEM and X.509 public PEM; never generate a fallback key.
        if (properties.privateKeyLocation() == null || !properties.privateKeyLocation().startsWith("file:")
                || properties.publicKeyLocation() == null || !properties.publicKeyLocation().startsWith("file:")) {
            throw new IllegalArgumentException("JWT PEM key locations must use external file: resources");
        }
        try (var privateStream = resources.getResource(properties.privateKeyLocation()).getInputStream();
             var publicStream = resources.getResource(properties.publicKeyLocation()).getInputStream()) {
            RSAPrivateKey privateKey = RsaKeyConverters.pkcs8().convert(privateStream);
            RSAPublicKey publicKey = RsaKeyConverters.x509().convert(publicStream);
            if (publicKey.getModulus().bitLength() < 2048 || !privateKey.getModulus().equals(publicKey.getModulus())) {
                throw new IllegalArgumentException("JWT RSA keys must match and be at least 2048 bits");
            }
            key = new RSAKey.Builder(publicKey).privateKey(privateKey)
                    .keyID(properties.keyId()).algorithm(JWSAlgorithm.RS256).keyUse(KeyUse.SIGNATURE).build();
        } catch (Exception e) {
            throw new IllegalStateException("Unable to load JWT RSA PEM keys", e);
        }
    }

    public RSAKey signingKey() {
        return key;
    }

    public Map<String, Object> publicJwks() {
        return Map.of("keys", List.of(key.toPublicJWK().toJSONObject()));
    }
}

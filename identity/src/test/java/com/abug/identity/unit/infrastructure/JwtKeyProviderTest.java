package com.abug.identity.unit.infrastructure;

import com.abug.identity.infrastructure.configuration.JwtKeyProvider;
import com.abug.identity.infrastructure.configuration.JwtProperties;
import com.abug.identity.infrastructure.web.controller.JwksController;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.DefaultResourceLoader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPairGenerator;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtKeyProviderTest {
    @TempDir
    Path directory;

    @Test
    void publicJwks_shouldExposeOnlyPublicRsaParametersAndContractMetadata() throws Exception {
        var generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        var pair = generator.generateKeyPair();
        Path privateFile = writePem("private.pem", "PRIVATE KEY", pair.getPrivate().getEncoded());
        Path publicFile = writePem("public.pem", "PUBLIC KEY", pair.getPublic().getEncoded());
        var provider = new JwtKeyProvider(properties(privateFile.toUri().toString(), publicFile.toUri().toString()), new DefaultResourceLoader());
        var response = new JwksController(provider).jwks();
        var keys = (List<Map<String, Object>>) response.get("keys");
        assertThat(keys).hasSize(1);
        assertThat(keys.getFirst()).containsEntry("kty", "RSA").containsEntry("alg", "RS256")
                .containsEntry("use", "sig").containsEntry("kid", "identity-test")
                .containsKeys("n", "e").doesNotContainKeys("d", "p", "q", "dp", "dq", "qi");
    }

    @Test
    void constructor_whenLocationsNotExternal_shouldFailClosed() {
        assertThatThrownBy(() -> new JwtKeyProvider(properties("classpath:private.pem", "classpath:public.pem"), new DefaultResourceLoader()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void constructor_whenKeyFilesMissing_shouldFailClosed() {
        assertThatThrownBy(() -> new JwtKeyProvider(properties(directory.resolve("missing-private.pem").toUri().toString(),
                directory.resolve("missing-public.pem").toUri().toString()), new DefaultResourceLoader()))
                .isInstanceOf(IllegalStateException.class);
    }

    private JwtProperties properties(String privateLocation, String publicLocation) {
        return new JwtProperties(privateLocation, publicLocation, "identity-test", "abug.com", "order-system", 3600, 7200);
    }

    private Path writePem(String name, String type, byte[] encoded) throws Exception {
        return Files.writeString(directory.resolve(name), "-----BEGIN " + type + "-----\n"
                + Base64.getMimeEncoder(64, new byte[]{'\n'}).encodeToString(encoded)
                + "\n-----END " + type + "-----\n");
    }
}

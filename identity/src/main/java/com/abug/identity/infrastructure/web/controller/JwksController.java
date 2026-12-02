package com.abug.identity.infrastructure.web.controller;

import com.abug.identity.infrastructure.configuration.JwtKeyProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequiredArgsConstructor
public class JwksController {
    private final JwtKeyProvider keys;

    @GetMapping("/oauth2/jwks")
    public Map<String, Object> jwks() {
        return keys.publicJwks();
    }
}

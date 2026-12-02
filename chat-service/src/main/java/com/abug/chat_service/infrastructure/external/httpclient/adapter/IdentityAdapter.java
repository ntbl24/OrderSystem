package com.abug.chat_service.infrastructure.external.httpclient.adapter;

import com.abug.chat_service.application.port.out.IdentityPort;
import com.abug.chat_service.domain.valueobject.UserId;
import com.abug.chat_service.common.configuration.CustomJwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;


@Component
@RequiredArgsConstructor
public class IdentityAdapter implements IdentityPort {
    private final CustomJwtDecoder jwtDecoder;

    public Snapshot introspect(String token){
        if (token == null || token.isBlank()) {
            return new Snapshot(false, null);
        }
        try {
            var jwt = jwtDecoder.decode(token);
            return new Snapshot(true, UserId.of(jwt.getSubject()));
        } catch (JwtException | IllegalArgumentException e) {
            return new Snapshot(false, null);
        }
    }
}

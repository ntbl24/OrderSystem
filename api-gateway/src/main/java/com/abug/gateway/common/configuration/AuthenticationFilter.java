package com.abug.gateway.common.configuration;

import com.abug.gateway.common.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.ObjectMapper;

/** JSON authentication failure handler; authentication itself belongs to the security chain. */
@Component
@RequiredArgsConstructor
public class AuthenticationFilter implements ServerAuthenticationEntryPoint {
    private final ObjectMapper objectMapper;

    @Override
    public Mono<Void> commence(ServerWebExchange exchange, AuthenticationException exception) {
        return Mono.defer(() -> {
            var response = exchange.getResponse();
            var body = objectMapper.writeValueAsBytes(ApiResponse.builder()
                    .code(1401).message("Unauthenticated").build());
            response.setStatusCode(HttpStatus.UNAUTHORIZED);
            response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
            response.getHeaders().set("WWW-Authenticate", "Bearer");
            return response.writeWith(Mono.just(response.bufferFactory().wrap(body)));
        });
    }
}

package com.abug.identity.infrastructure.configuration;

import java.text.ParseException;

import com.abug.identity.common.exception.AppException;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jwt.SignedJWT;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

@Component
public class CustomJwtDecoder implements JwtDecoder {
    private final com.abug.identity.application.usecase.interfaces.JwtServiceInterface jwtService;

    public CustomJwtDecoder(com.abug.identity.application.usecase.interfaces.JwtServiceInterface jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public Jwt decode(String token) throws JwtException {
        try {
            SignedJWT signedJWT = jwtService.verifyToken(token, false);

            return new Jwt(token,
                    signedJWT.getJWTClaimsSet().getIssueTime().toInstant(),
                    signedJWT.getJWTClaimsSet().getExpirationTime().toInstant(),
                    signedJWT.getHeader().toJSONObject(),
                    signedJWT.getJWTClaimsSet().getClaims()
            );

        } catch (ParseException | JOSEException | AppException e) {
            throw new JwtException("Invalid token", e);
        }
    }
}
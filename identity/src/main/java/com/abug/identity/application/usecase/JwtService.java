package com.abug.identity.application.usecase;

import com.abug.identity.application.port.out.InvalidatedTokenRepository;
import com.abug.identity.application.usecase.interfaces.JwtServiceInterface;
import com.abug.identity.common.exception.AppException;
import com.abug.identity.common.exception.ErrorCode;
import com.abug.identity.domain.User;
import com.abug.identity.infrastructure.configuration.JwtProperties;
import com.nimbusds.jose.*;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.abug.identity.infrastructure.configuration.JwtKeyProvider;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.text.ParseException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class JwtService implements JwtServiceInterface {

    private final InvalidatedTokenRepository invalidatedTokenRepository;
    private final JwtScopeBuilder scopeBuilder;
    private final JwtProperties jwtProperties;
    private final JwtKeyProvider keyProvider;

    @Override
    public String generateToken(User user) {
        JWSHeader header = new JWSHeader.Builder(JWSAlgorithm.RS256)
                .keyID(jwtProperties.keyId()).type(JOSEObjectType.JWT).build();

        JWTClaimsSet claimsSet = new JWTClaimsSet.Builder()
                .subject(user.getId().toString())
                .issuer(jwtProperties.issuer())
                .audience(jwtProperties.audience())
                .issueTime(new Date())
                .expirationTime(new Date(
                        Instant.now().plus(jwtProperties.validDuration(), ChronoUnit.SECONDS).toEpochMilli()
                ))
                .jwtID(UUID.randomUUID().toString())
                .claim("scope", scopeBuilder.build(user))
                .build();

        Payload payload = new Payload(claimsSet.toJSONObject());

        JWSObject jwsObject = new JWSObject(header, payload);

        try{
            jwsObject.sign(new RSASSASigner(keyProvider.signingKey()));
            return jwsObject.serialize();
        } catch (JOSEException e){
            throw new RuntimeException();
        }
    }

    @Override
    public SignedJWT verifyToken(String token, boolean isRefresh) throws ParseException, JOSEException {
        SignedJWT signedJWT = SignedJWT.parse(token);
        if (!JWSAlgorithm.RS256.equals(signedJWT.getHeader().getAlgorithm())
                || !jwtProperties.keyId().equals(signedJWT.getHeader().getKeyID())
                || (signedJWT.getHeader().getCriticalParams() != null && !signedJWT.getHeader().getCriticalParams().isEmpty())
                || !signedJWT.verify(new RSASSAVerifier(keyProvider.signingKey().toRSAPublicKey()))) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        var claims = signedJWT.getJWTClaimsSet();
        Instant now = Instant.now();
        if (!jwtProperties.issuer().equals(claims.getIssuer())
                || !claims.getAudience().contains(jwtProperties.audience())
                || claims.getSubject() == null || claims.getSubject().isBlank()
                || claims.getJWTID() == null || claims.getJWTID().isBlank()
                || claims.getStringClaim("scope") == null
                || claims.getIssueTime() == null || claims.getExpirationTime() == null) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        try {
            UUID.fromString(claims.getSubject());
        } catch (IllegalArgumentException e) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }
        Instant issuedAt = claims.getIssueTime().toInstant();
        Instant expiresAt = claims.getExpirationTime().toInstant();
        // Compatibility: the same token can refresh after exp, until iat + refresh-duration.
        Instant acceptanceEnd = isRefresh ? issuedAt.plusSeconds(jwtProperties.refreshDuration()) : expiresAt;
        if (issuedAt.isAfter(now) || !expiresAt.isAfter(issuedAt) || !acceptanceEnd.isAfter(now)
                || (claims.getNotBeforeTime() != null && claims.getNotBeforeTime().toInstant().isAfter(now))) {
            throw new AppException(ErrorCode.UNAUTHENTICATED);
        }

        if(invalidatedTokenRepository.existsById(signedJWT.getJWTClaimsSet().getJWTID()))
            throw new AppException(ErrorCode.UNAUTHENTICATED);


        return signedJWT;
    }
}

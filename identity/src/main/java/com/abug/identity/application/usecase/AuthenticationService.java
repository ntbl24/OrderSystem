package com.abug.identity.application.usecase;

import com.abug.identity.application.dto.IntrospectResult;
import com.abug.identity.application.port.in.AuthenticationUseCase;
import com.abug.identity.application.port.in.IntrospectUseCase;
import com.abug.identity.application.port.in.LogoutUserCase;
import com.abug.identity.application.port.in.RefreshTokenUseCase;
import com.abug.identity.application.port.in.command.IntrospectCommand;
import com.abug.identity.application.port.out.InvalidatedTokenRepository;
import com.abug.identity.application.port.out.UserRepository;
import com.abug.identity.application.usecase.interfaces.JwtServiceInterface;
import com.abug.identity.common.exception.AppException;
import com.abug.identity.common.exception.ErrorCode;
import com.abug.identity.domain.InvalidatedToken;
import com.abug.identity.domain.User;
import com.abug.identity.domain.UserId;
import com.nimbusds.jose.*;
import com.nimbusds.jwt.SignedJWT;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.ParseException;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthenticationService implements AuthenticationUseCase, RefreshTokenUseCase, LogoutUserCase, IntrospectUseCase {
    private final UserRepository userRepository;
    private final InvalidatedTokenRepository invalidatedTokenRepository;
    private final JwtServiceInterface jwtService;
    private final PasswordEncoder passwordEncoder;

    @Override
    public IntrospectResult introspect(IntrospectCommand command) throws ParseException {
        boolean isValid = true;
        SignedJWT jwt = null;
        try{
            jwt = jwtService.verifyToken(command.token(), false);
        } catch (AppException | JOSEException | ParseException e){
            isValid = false;
        }
        return new IntrospectResult(isValid,
                Objects.nonNull(jwt)
                        ? UserId.of(jwt.getJWTClaimsSet().getSubject())
                        : null
    );
    }

    @Override
    public String authenticate(String username, String password) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new AppException(ErrorCode.USER_NOT_EXISTED));

        boolean authenticated = passwordEncoder.matches(password, user.getPassword());

        if(!authenticated) throw new AppException(ErrorCode.UNAUTHENTICATED);

        return jwtService.generateToken(user);
    }

    @Override
    @Transactional
    public String refresh(String token) throws ParseException, JOSEException {
        SignedJWT signedJWT = jwtService.verifyToken(token, true);
        var jit = signedJWT.getJWTClaimsSet().getJWTID();
        var expiryTime = signedJWT.getJWTClaimsSet().getExpirationTime().toInstant();

        InvalidatedToken invalidatedToken = InvalidatedToken.create(jit, expiryTime);

        invalidatedTokenRepository.save(invalidatedToken);

        UserId userId = UserId.of(signedJWT.getJWTClaimsSet().getSubject());

        User user = userRepository.findById(userId).orElseThrow(() -> new AppException(ErrorCode.UNAUTHENTICATED));

        return jwtService.generateToken(user);
    }

    @Override
    @Transactional
    public void logout(String token) throws ParseException, JOSEException {
        var signToken = jwtService.verifyToken(token, true);

        String jit = signToken.getJWTClaimsSet().getJWTID();
        Date expiryTime = signToken.getJWTClaimsSet().getExpirationTime();

        InvalidatedToken invalidatedToken = InvalidatedToken.create(jit, expiryTime.toInstant());

        invalidatedTokenRepository.save(invalidatedToken);
    }
}

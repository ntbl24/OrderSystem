package com.abug.identity.unit.application;

import com.abug.identity.IdentityFixtures;
import com.abug.identity.application.port.in.command.IntrospectCommand;
import com.abug.identity.application.port.out.InvalidatedTokenRepository;
import com.abug.identity.application.port.out.UserRepository;
import com.abug.identity.application.usecase.AuthenticationService;
import com.abug.identity.application.usecase.interfaces.JwtServiceInterface;
import com.abug.identity.common.exception.AppException;
import com.abug.identity.common.exception.ErrorCode;
import com.abug.identity.domain.InvalidatedToken;
import com.abug.identity.domain.User;
import com.abug.identity.domain.UserId;
import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.text.ParseException;
import java.time.Instant;
import java.util.Date;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {
    private static final UserId USER_ID = IdentityFixtures.DEFAULT_USER_ID;
    private static final Instant ISSUED_AT = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant EXPIRES_AT = Instant.parse("2026-01-01T01:00:00Z");
    private static final String TOKEN_ID = "session-to-invalidate";
    private static final String RAW_TOKEN = "header.payload.signature";

    @Mock
    private UserRepository userRepository;

    @Mock
    private InvalidatedTokenRepository invalidatedTokenRepository;

    @Mock
    private JwtServiceInterface jwtService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthenticationService authenticationService;

    private User user;

    @BeforeEach
    void setUp() {
        user = IdentityFixtures.aUser();
    }

    @Test
    void authenticate_whenCredentialsValid_shouldReturnGeneratedToken() {
        // Given
        when(userRepository.findByUsername("customer")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches(IdentityFixtures.DEFAULT_PASSWORD, user.getPassword())).thenReturn(true);
        when(jwtService.generateToken(user)).thenReturn("signed-jwt-token");

        // When
        String token = authenticationService.authenticate("customer", IdentityFixtures.DEFAULT_PASSWORD);

        // Then
        assertThat(token).isEqualTo("signed-jwt-token");
        verify(jwtService).generateToken(user);
        verifyNoInteractions(invalidatedTokenRepository);
    }

    @Test
    void authenticate_whenUserMissing_shouldThrowUserNotExisted() {
        // Given
        when(userRepository.findByUsername("customer")).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> authenticationService.authenticate("customer", IdentityFixtures.DEFAULT_PASSWORD))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.USER_NOT_EXISTED));
        verifyNoInteractions(passwordEncoder, jwtService, invalidatedTokenRepository);
    }

    @Test
    void authenticate_whenPasswordIncorrect_shouldThrowUnauthenticated() {
        // Given
        when(userRepository.findByUsername("customer")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("wrong-password", user.getPassword())).thenReturn(false);

        // When / Then
        assertThatThrownBy(() -> authenticationService.authenticate("customer", "wrong-password"))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHENTICATED));
        verifyNoInteractions(jwtService, invalidatedTokenRepository);
    }

    @Test
    void introspect_whenTokenValid_shouldReturnValidWithUserId() throws Exception {
        // Given
        when(jwtService.verifyToken(RAW_TOKEN, false)).thenReturn(signedJwt());

        // When
        var result = authenticationService.introspect(new IntrospectCommand(RAW_TOKEN));

        // Then
        assertThat(result.valid()).isTrue();
        assertThat(result.userId()).isEqualTo(USER_ID);
    }

    @Test
    void introspect_whenVerifyThrowsAppException_shouldReturnInvalid() throws Exception {
        // Given
        when(jwtService.verifyToken(RAW_TOKEN, false)).thenThrow(new AppException(ErrorCode.UNAUTHENTICATED));

        // When
        var result = authenticationService.introspect(new IntrospectCommand(RAW_TOKEN));

        // Then
        assertThat(result.valid()).isFalse();
        assertThat(result.userId()).isNull();
    }

    @Test
    void introspect_whenVerifyThrowsParseOrJoseException_shouldReturnInvalid() throws Exception {
        // Given
        when(jwtService.verifyToken(RAW_TOKEN, false)).thenThrow(new ParseException("malformed", 0));

        // When
        var result = authenticationService.introspect(new IntrospectCommand(RAW_TOKEN));

        // Then
        assertThat(result.valid()).isFalse();
        assertThat(result.userId()).isNull();
    }

    @Test
    void refresh_whenTokenValidAndUserExists_shouldInvalidateOldTokenAndReturnNewToken() throws Exception {
        // Given
        when(jwtService.verifyToken(RAW_TOKEN, true)).thenReturn(signedJwt());
        when(userRepository.findById(USER_ID)).thenReturn(Optional.of(user));
        when(jwtService.generateToken(user)).thenReturn("rotated-jwt-token");

        // When
        String refreshed = authenticationService.refresh(RAW_TOKEN);

        // Then
        assertThat(refreshed).isEqualTo("rotated-jwt-token");
        ArgumentCaptor<InvalidatedToken> captor = ArgumentCaptor.forClass(InvalidatedToken.class);
        verify(invalidatedTokenRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(TOKEN_ID);
        assertThat(captor.getValue().getExpiryTime()).isEqualTo(EXPIRES_AT);
        verify(userRepository).findById(USER_ID);
        verify(userRepository, never()).findByUsername(any());
    }

    @Test
    void refresh_whenUserMissing_shouldThrowUnauthenticated() throws Exception {
        // Given
        when(jwtService.verifyToken(RAW_TOKEN, true)).thenReturn(signedJwt());
        when(userRepository.findById(USER_ID)).thenReturn(Optional.empty());

        // When / Then
        assertThatThrownBy(() -> authenticationService.refresh(RAW_TOKEN))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHENTICATED));
        verify(jwtService, never()).generateToken(any());
    }

    @Test
    void refresh_whenTokenInvalid_shouldNotSaveOrLoadUser() throws Exception {
        // Given
        when(jwtService.verifyToken(RAW_TOKEN, true)).thenThrow(new AppException(ErrorCode.UNAUTHENTICATED));

        // When / Then
        assertThatThrownBy(() -> authenticationService.refresh(RAW_TOKEN))
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHENTICATED));
        verifyNoInteractions(invalidatedTokenRepository, userRepository);
    }

    @Test
    void logout_whenTokenValid_shouldPersistInvalidatedToken() throws Exception {
        // Given
        when(jwtService.verifyToken(RAW_TOKEN, true)).thenReturn(signedJwt());

        // When
        authenticationService.logout(RAW_TOKEN);

        // Then
        ArgumentCaptor<InvalidatedToken> captor = ArgumentCaptor.forClass(InvalidatedToken.class);
        verify(invalidatedTokenRepository).save(captor.capture());
        assertThat(captor.getValue().getId()).isEqualTo(TOKEN_ID);
        assertThat(captor.getValue().getExpiryTime()).isEqualTo(EXPIRES_AT);
        verifyNoInteractions(userRepository);
    }

    @Test
    void logout_whenVerificationFails_shouldPropagateWithoutSaving() throws Exception {
        // Given
        when(jwtService.verifyToken(RAW_TOKEN, true)).thenThrow(new JOSEException("bad signature"));

        // When / Then
        assertThatThrownBy(() -> authenticationService.logout(RAW_TOKEN))
                .isInstanceOf(JOSEException.class);
        verifyNoInteractions(invalidatedTokenRepository, userRepository);
    }

    private SignedJWT signedJwt() {
        return new SignedJWT(
                new JWSHeader(JWSAlgorithm.HS512),
                new JWTClaimsSet.Builder()
                        .subject(USER_ID.toString())
                        .issuer("abug.com")
                        .issueTime(Date.from(ISSUED_AT))
                        .expirationTime(Date.from(EXPIRES_AT))
                        .jwtID(TOKEN_ID)
                        .build());
    }
}

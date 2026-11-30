package com.abug.identity.unit.infrastructure;

import com.abug.identity.common.exception.AppException;
import com.abug.identity.common.exception.ErrorCode;
import com.abug.identity.infrastructure.security.SecurityContextCurrentUserAdapter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityContextCurrentUserAdapterTest {
    private final SecurityContextCurrentUserAdapter adapter = new SecurityContextCurrentUserAdapter();

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void currentUserId_whenAuthenticatedWithUuidPrincipal_shouldReturnUuid() {
        // Given
        UUID expectedId = UUID.randomUUID();
        var auth = new TestingAuthenticationToken(expectedId.toString(), null);
        auth.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(auth);

        // When
        UUID actual = adapter.currentUserId();

        // Then
        assertThat(actual).isEqualTo(expectedId);
    }

    @Test
    void currentUserId_whenNoAuthenticationInContext_shouldThrowUnauthenticated() {
        // Given
        SecurityContextHolder.clearContext();

        // When / Then
        assertThatThrownBy(adapter::currentUserId)
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHENTICATED));
    }

    @Test
    void currentUserId_whenNotAuthenticated_shouldThrowUnauthenticated() {
        // Given
        var auth = new TestingAuthenticationToken(UUID.randomUUID().toString(), null);
        auth.setAuthenticated(false);
        SecurityContextHolder.getContext().setAuthentication(auth);

        // When / Then
        assertThatThrownBy(adapter::currentUserId)
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHENTICATED));
    }

    @Test
    void currentUserId_whenPrincipalNotUuid_shouldThrowUnauthenticated() {
        // Given
        var auth = new TestingAuthenticationToken("anonymousUser", null);
        auth.setAuthenticated(true);
        SecurityContextHolder.getContext().setAuthentication(auth);

        // When / Then
        assertThatThrownBy(adapter::currentUserId)
                .isInstanceOfSatisfying(AppException.class,
                        exception -> assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.UNAUTHENTICATED));
    }
}


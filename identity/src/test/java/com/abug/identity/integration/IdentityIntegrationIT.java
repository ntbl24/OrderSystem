package com.abug.identity.integration;

import com.abug.identity.TestcontainersConfig;
import com.abug.identity.common.constant.PredefinedRole;
import com.abug.identity.common.response.ApiResponse;
import com.abug.identity.infrastructure.persistence.entity.RoleEntity;
import com.abug.identity.infrastructure.persistence.entity.UserEntity;
import com.abug.identity.infrastructure.persistence.repository.InvalidatedTokenJpaRepository;
import com.abug.identity.infrastructure.persistence.repository.OutboxEventJpaRepository;
import com.abug.identity.infrastructure.persistence.repository.PermissionJpaRepository;
import com.abug.identity.infrastructure.persistence.repository.RoleJpaRepository;
import com.abug.identity.infrastructure.persistence.repository.UserJpaRepository;
import com.abug.identity.infrastructure.web.dto.AuthenticationRequest;
import com.abug.identity.infrastructure.web.dto.AuthenticationResponse;
import com.abug.identity.infrastructure.web.dto.IntrospectRequest;
import com.abug.identity.infrastructure.web.dto.IntrospectResponse;
import com.abug.identity.infrastructure.web.dto.LogoutRequest;
import com.abug.identity.infrastructure.web.dto.RefreshRequest;
import com.abug.identity.infrastructure.web.dto.UserCreationRequest;
import com.abug.identity.infrastructure.web.dto.UserResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.client.RestTestClient;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"spring.task.scheduling.enabled=false"}
)
@AutoConfigureRestTestClient
@Import(TestcontainersConfig.class)
class IdentityIntegrationIT {
    @Autowired
    private RestTestClient restTestClient;

    @Autowired
    private UserJpaRepository userJpaRepository;

    @Autowired
    private RoleJpaRepository roleJpaRepository;

    @Autowired
    private PermissionJpaRepository permissionJpaRepository;

    @Autowired
    private InvalidatedTokenJpaRepository invalidatedTokenJpaRepository;

    @Autowired
    private OutboxEventJpaRepository outboxEventJpaRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private KafkaTemplate<String, Object> kafkaTemplate;

    @AfterEach
    void cleanUp() {
        userJpaRepository.deleteAll();
        roleJpaRepository.deleteAll();
        permissionJpaRepository.deleteAll();
        invalidatedTokenJpaRepository.deleteAll();
        outboxEventJpaRepository.deleteAll();
    }

    @Test
    void registerAuthenticateAndGetMyInfo_endToEnd() {
        // Given
        roleJpaRepository.save(new RoleEntity(PredefinedRole.USER_ROLE, "Default user role", Set.of()));
        var registration = new UserCreationRequest("alice", "Secret123!", "alice@example.com");

        // When: register
        ApiResponse<UserResponse> created = restTestClient.post()
                .uri("/users/registration")
                .body(registration)
                .exchange()
                .expectStatus().isOk()
                .expectBody(new ParameterizedTypeReference<ApiResponse<UserResponse>>() {})
                .returnResult()
                .getResponseBody();

        // Then: user & outbox event persisted
        assertThat(created).isNotNull();
        assertThat(created.isSuccess()).isTrue();
        assertThat(created.getData().username()).isEqualTo("alice");
        assertThat(userJpaRepository.existsByUserName("alice")).isTrue();
        assertThat(outboxEventJpaRepository.findTop100ByPublishedFalseOrderByCreatedAtAsc())
                .singleElement()
                .satisfies(event -> {
                    assertThat(event.getAggregateType()).isEqualTo("USER");
                    assertThat(event.getEventType()).isEqualTo("NotificationRequest");
                });

        // When: authenticate
        String token = authenticate("alice", "Secret123!");

        // Then: fetch my-info with bearer token
        ApiResponse<UserResponse> myInfo = restTestClient.get()
                .uri("/users/my-info")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .exchange()
                .expectStatus().isOk()
                .expectBody(new ParameterizedTypeReference<ApiResponse<UserResponse>>() {})
                .returnResult()
                .getResponseBody();

        assertThat(myInfo).isNotNull();
        assertThat(myInfo.getData().username()).isEqualTo("alice");
        assertThat(myInfo.getData().email()).isEqualTo("alice@example.com");
    }

    @Test
    void refreshAndLogout_shouldRotateAndInvalidateTokensInDatabase() {
        // Given
        roleJpaRepository.save(new RoleEntity(PredefinedRole.USER_ROLE, "Default user role", Set.of()));
        restTestClient.post()
                .uri("/users/registration")
                .body(new UserCreationRequest("bob_user", "Secret123!", "bob@example.com"))
                .exchange()
                .expectStatus().isOk();

        String initialToken = authenticate("bob_user", "Secret123!");

        // When: refresh token
        ApiResponse<AuthenticationResponse> refreshResponse = restTestClient.post()
                .uri("/auth/refresh")
                .body(new RefreshRequest(initialToken))
                .exchange()
                .expectStatus().isOk()
                .expectBody(new ParameterizedTypeReference<ApiResponse<AuthenticationResponse>>() {})
                .returnResult()
                .getResponseBody();

        assertThat(refreshResponse).isNotNull();
        String rotatedToken = refreshResponse.getData().token();
        assertThat(rotatedToken).isNotBlank().isNotEqualTo(initialToken);
        assertThat(invalidatedTokenJpaRepository.count()).isEqualTo(1);

        // Then: old token cannot be refreshed again
        restTestClient.post()
                .uri("/auth/refresh")
                .body(new RefreshRequest(initialToken))
                .exchange()
                .expectStatus().isUnauthorized();

        // And: rotated token introspects as valid
        ApiResponse<IntrospectResponse> introspectResponse = restTestClient.post()
                .uri("/auth/introspect")
                .body(new IntrospectRequest(rotatedToken))
                .exchange()
                .expectStatus().isOk()
                .expectBody(new ParameterizedTypeReference<ApiResponse<IntrospectResponse>>() {})
                .returnResult()
                .getResponseBody();

        assertThat(introspectResponse).isNotNull();
        assertThat(introspectResponse.getData().valid()).isTrue();

        // When: logout with rotated token
        restTestClient.post()
                .uri("/auth/logout")
                .body(new LogoutRequest(rotatedToken))
                .exchange()
                .expectStatus().isOk();

        // Then: rotated token is invalidated and cannot refresh
        assertThat(invalidatedTokenJpaRepository.count()).isEqualTo(2);
        restTestClient.post()
                .uri("/auth/refresh")
                .body(new RefreshRequest(rotatedToken))
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void roleBasedAccessControl_shouldRejectUnauthenticatedAndUserRoleForAdminEndpoints() {
        // Given
        RoleEntity userRole = roleJpaRepository.save(new RoleEntity(PredefinedRole.USER_ROLE, "User", Set.of()));
        RoleEntity adminRole = roleJpaRepository.save(new RoleEntity(PredefinedRole.ADMIN_ROLE, "Admin", Set.of()));

        userJpaRepository.save(new UserEntity(
                UUID.randomUUID(), "regular@example.com", "regular",
                passwordEncoder.encode("Secret123!"), true, Set.of(userRole)));
        userJpaRepository.save(new UserEntity(
                UUID.randomUUID(), "admin@example.com", "admin_user",
                passwordEncoder.encode("Secret123!"), true, Set.of(adminRole)));

        String userToken = authenticate("regular", "Secret123!");
        String adminToken = authenticate("admin_user", "Secret123!");

        // When / Then: unauthenticated -> 401
        restTestClient.get()
                .uri("/users/my-info")
                .exchange()
                .expectStatus().isUnauthorized();

        // When / Then: USER role calling admin endpoint -> 403
        restTestClient.get()
                .uri("/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + userToken)
                .exchange()
                .expectStatus().isForbidden();

        // When / Then: ADMIN role calling admin endpoint -> 200
        restTestClient.get()
                .uri("/users")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .exchange()
                .expectStatus().isOk();
    }

    private String authenticate(String username, String password) {
        ApiResponse<AuthenticationResponse> response = restTestClient.post()
                .uri("/auth/token")
                .body(new AuthenticationRequest(username, password))
                .exchange()
                .expectStatus().isOk()
                .expectBody(new ParameterizedTypeReference<ApiResponse<AuthenticationResponse>>() {})
                .returnResult()
                .getResponseBody();

        assertThat(response).isNotNull();
        return response.getData().token();
    }
}


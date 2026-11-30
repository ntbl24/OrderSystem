package com.abug.identity.slice.persistence;

import com.abug.identity.TestcontainersConfig;
import com.abug.identity.application.port.out.InvalidatedTokenRepository;
import com.abug.identity.application.port.out.OutboxRepository;
import com.abug.identity.application.port.out.PermissionRepository;
import com.abug.identity.application.port.out.RoleRepository;
import com.abug.identity.application.port.out.UserRepository;
import com.abug.identity.domain.EventId;
import com.abug.identity.domain.InvalidatedToken;
import com.abug.identity.domain.OutboxEvent;
import com.abug.identity.domain.Permission;
import com.abug.identity.domain.Role;
import com.abug.identity.domain.User;
import com.abug.identity.infrastructure.persistence.adpater.JpaInvalidatedTokenAdapter;
import com.abug.identity.infrastructure.persistence.adpater.JpaOutboxEventAdapter;
import com.abug.identity.infrastructure.persistence.adpater.JpaPermissionAdapter;
import com.abug.identity.infrastructure.persistence.adpater.JpaRoleAdapter;
import com.abug.identity.infrastructure.persistence.adpater.JpaUserAdapter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({
        TestcontainersConfig.class,
        JpaUserAdapter.class,
        JpaRoleAdapter.class,
        JpaPermissionAdapter.class,
        JpaInvalidatedTokenAdapter.class,
        JpaOutboxEventAdapter.class
})
class IdentityPersistenceIT {
    @Autowired
    private PermissionRepository permissionRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private InvalidatedTokenRepository invalidatedTokenRepository;

    @Autowired
    private OutboxRepository outboxRepository;

    @Test
    void saveAndFindUser_withRolesAndPermissions_shouldPersistAndReconstitute() {
        // Given
        Permission readProfile = permissionRepository.save(Permission.create("READ_PROFILE", "Read profile"));
        Role userRole = roleRepository.save(Role.create("USER", "Default user role", Set.of(readProfile)));
        User user = User.create("buyer@example.com", "buyer", "encoded-pass", false, Set.of(userRole));

        // When
        User saved = userRepository.save(user);

        // Then
        assertThat(userRepository.existsByUsername("buyer")).isTrue();
        assertThat(userRepository.findByUsername("buyer"))
                .isPresent()
                .get()
                .satisfies(found -> {
                    assertThat(found.getId()).isEqualTo(saved.getId());
                    assertThat(found.getEmail()).isEqualTo("buyer@example.com");
                    assertThat(found.getRoles())
                            .singleElement()
                            .satisfies(role -> {
                                assertThat(role.getName()).isEqualTo("USER");
                                assertThat(role.getPermissions())
                                        .singleElement()
                                        .extracting(Permission::getName)
                                        .isEqualTo("READ_PROFILE");
                            });
                });
    }

    @Test
    void invalidatedTokenRepository_shouldPersistAndReportExistence() {
        // Given
        InvalidatedToken token = InvalidatedToken.create("revoked-jti", Instant.parse("2026-12-31T23:59:59Z"));

        // When
        invalidatedTokenRepository.save(token);

        // Then
        assertThat(invalidatedTokenRepository.existsById("revoked-jti")).isTrue();
        assertThat(invalidatedTokenRepository.existsById("other-jti")).isFalse();
    }

    @Test
    void outboxRepository_findTop100ByPublishedFalse_shouldReturnOnlyUnpublishedEvents() {
        // Given
        UUID aggregateId = UUID.randomUUID();
        OutboxEvent pending = OutboxEvent.create(
                EventId.generate(), aggregateId, "USER", "NotificationRequest",
                "notification-delivery", "{\"pending\":true}", false);
        OutboxEvent published = OutboxEvent.create(
                EventId.generate(), aggregateId, "USER", "NotificationRequest",
                "notification-delivery", "{\"published\":true}", true);
        outboxRepository.save(pending);
        outboxRepository.save(published);

        // When
        List<OutboxEvent> results = outboxRepository.findTop100ByPublishedFalseOrderByCreatedAtAsc();

        // Then
        assertThat(results)
                .extracting(OutboxEvent::getId)
                .containsExactly(pending.getId());
    }
}


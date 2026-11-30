package com.abug.identity.unit.infrastructure;

import com.abug.identity.IdentityFixtures;
import com.abug.identity.domain.EventId;
import com.abug.identity.domain.InvalidatedToken;
import com.abug.identity.domain.OutboxEvent;
import com.abug.identity.domain.Permission;
import com.abug.identity.domain.Role;
import com.abug.identity.domain.User;
import com.abug.identity.infrastructure.persistence.IdentityPersistenceMapper;
import com.abug.identity.infrastructure.persistence.entity.InvalidatedTokenEntity;
import com.abug.identity.infrastructure.persistence.entity.OutboxEventEntity;
import com.abug.identity.infrastructure.persistence.entity.PermissionEntity;
import com.abug.identity.infrastructure.persistence.entity.RoleEntity;
import com.abug.identity.infrastructure.persistence.entity.UserEntity;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class IdentityPersistenceMapperTest {
    @Test
    void userMapping_shouldRoundTripDomainAndEntityIncludingNestedRolesAndPermissions() {
        // Given
        User domainUser = IdentityFixtures.aUser();

        // When
        UserEntity entity = IdentityPersistenceMapper.entity(domainUser);
        User mappedBack = IdentityPersistenceMapper.domain(entity);

        // Then
        assertThat(mappedBack.getId()).isEqualTo(domainUser.getId());
        assertThat(mappedBack.getEmail()).isEqualTo(domainUser.getEmail());
        assertThat(mappedBack.getUserName()).isEqualTo(domainUser.getUserName());
        assertThat(mappedBack.getPassword()).isEqualTo(domainUser.getPassword());
        assertThat(mappedBack.isEmailVerified()).isFalse();
        assertThat(mappedBack.getRoles())
                .singleElement()
                .satisfies(role -> {
                    assertThat(role.getName()).isEqualTo("USER");
                    assertThat(role.getPermissions())
                            .singleElement()
                            .extracting(Permission::getName)
                            .isEqualTo("READ_PROFILE");
                });
    }

    @Test
    void roleAndUserMapping_whenNestedSetsNull_shouldDefaultToEmptySets() {
        // Given
        Role roleWithNullPermissions = Role.create("EMPTY", "No perms");
        User userWithNullRoles = User.reconstitute(
                IdentityFixtures.DEFAULT_USER_ID, "a@b.com", "alice", "hash", true, null);
        RoleEntity roleEntityWithNullPerms = new RoleEntity("EMPTY", "No perms", null);
        UserEntity userEntityWithNullRoles = new UserEntity(
                IdentityFixtures.DEFAULT_USER_ID.value(), "a@b.com", "alice", "hash", true, null);

        // When / Then
        assertThat(IdentityPersistenceMapper.entity(roleWithNullPermissions).getPermissions()).isEmpty();
        assertThat(IdentityPersistenceMapper.domain(roleEntityWithNullPerms).getPermissions()).isEmpty();
        assertThat(IdentityPersistenceMapper.entity(userWithNullRoles).getRoles()).isEmpty();
        assertThat(IdentityPersistenceMapper.domain(userEntityWithNullRoles).getRoles()).isEmpty();
    }

    @Test
    void invalidatedTokenMapping_shouldRoundTripIdAndExpiryTime() {
        // Given
        Instant expiry = Instant.parse("2026-12-01T00:00:00Z");
        InvalidatedToken token = InvalidatedToken.create("token-jti", expiry);

        // When
        InvalidatedTokenEntity entity = IdentityPersistenceMapper.entity(token);
        InvalidatedToken mappedBack = IdentityPersistenceMapper.domain(entity);

        // Then
        assertThat(mappedBack.getId()).isEqualTo("token-jti");
        assertThat(mappedBack.getExpiryTime()).isEqualTo(expiry);
    }

    @Test
    void outboxEventMapping_shouldRoundTripAllPersistedFields() {
        // Given
        UUID id = UUID.randomUUID();
        UUID aggregateId = UUID.randomUUID();
        OutboxEventEntity entity = OutboxEventEntity.create(
                id, aggregateId, "USER", "NotificationRequest", "notification-delivery", "{\"a\":1}", true);

        // When
        OutboxEvent domain = IdentityPersistenceMapper.domain(entity);
        OutboxEventEntity roundTripped = IdentityPersistenceMapper.entity(domain);

        // Then
        assertThat(domain.getId()).isEqualTo(EventId.of(id));
        assertThat(domain.getAggregateId()).isEqualTo(aggregateId);
        assertThat(domain.getAggregateType()).isEqualTo("USER");
        assertThat(domain.getEventType()).isEqualTo("NotificationRequest");
        assertThat(domain.getPayload()).isEqualTo("{\"a\":1}");
        assertThat(domain.isPublished()).isTrue();
        assertThat(roundTripped.getId()).isEqualTo(id);
        assertThat(roundTripped.isPublished()).isTrue();
    }

    @Test
    void permissionMapping_shouldRoundTripNameAndDescription() {
        // Given
        Permission permission = Permission.create("WRITE", "Write access");

        // When
        PermissionEntity entity = IdentityPersistenceMapper.entity(permission);
        Permission mappedBack = IdentityPersistenceMapper.domain(entity);

        // Then
        assertThat(mappedBack.getName()).isEqualTo("WRITE");
        assertThat(mappedBack.getDescription()).isEqualTo("Write access");
    }
}


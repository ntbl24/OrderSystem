package com.abug.identity.unit.application;

import com.abug.identity.application.usecase.JwtScopeBuilder;
import com.abug.identity.domain.Permission;
import com.abug.identity.domain.Role;
import com.abug.identity.domain.User;
import com.abug.identity.domain.UserId;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class JwtScopeBuilderTest {
    private final JwtScopeBuilder scopeBuilder = new JwtScopeBuilder();

    @Test
    void build_whenUserHasRolesAndPermissions_shouldJoinRolePrefixedAndPermissionNames() {
        // Given
        Role role = Role.create("ADMIN", "Administrator", Set.of(Permission.create("MANAGE_USERS", "Manage users")));
        User user = User.reconstitute(
                UserId.generate(), "admin@example.com", "admin", "secret", true, Set.of(role));

        // When
        String scope = scopeBuilder.build(user);

        // Then
        assertThat(scope.split(" ")).containsExactlyInAnyOrder("ROLE_ADMIN", "MANAGE_USERS");
    }

    @Test
    void build_whenUserHasNoRoles_shouldReturnEmptyString() {
        // Given
        User user = User.reconstitute(
                UserId.generate(), "user@example.com", "user", "secret", false, Set.of());

        // When
        String scope = scopeBuilder.build(user);

        // Then
        assertThat(scope).isEmpty();
    }

    @Test
    void build_whenRoleHasNullPermissions_shouldIncludeOnlyRole() {
        // Given
        Role role = Role.create("USER", "User");
        User user = User.reconstitute(
                UserId.generate(), "user@example.com", "user", "secret", false, Set.of(role));

        // When
        String scope = scopeBuilder.build(user);

        // Then
        assertThat(scope).isEqualTo("ROLE_USER");
    }
}


package com.abug.identity.unit.application;

import com.abug.identity.IdentityFixtures;
import com.abug.identity.application.port.in.command.RoleCommand;
import com.abug.identity.application.port.out.PermissionRepository;
import com.abug.identity.application.port.out.RoleRepository;
import com.abug.identity.application.usecase.RoleService;
import com.abug.identity.domain.Permission;
import com.abug.identity.domain.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoleServiceTest {
    @Mock
    private RoleRepository roleRepository;

    @Mock
    private PermissionRepository permissionRepository;

    @InjectMocks
    private RoleService roleService;

    @Test
    void create_whenPermissionsResolved_shouldBuildRoleWithResolvedPermissions() {
        // Given
        Permission permission = IdentityFixtures.aPermission();
        when(permissionRepository.findAllById(Set.of("READ_PROFILE"))).thenReturn(Set.of(permission));
        var command = new RoleCommand("USER", "Customer role", Set.of("READ_PROFILE"));

        // When
        Role created = roleService.create(command);

        // Then
        assertThat(created.getName()).isEqualTo("USER");
        assertThat(created.getDescription()).isEqualTo("Customer role");
        assertThat(created.getPermissions()).containsExactly(permission);
        verify(permissionRepository).findAllById(Set.of("READ_PROFILE"));
    }

    @Test
    void getAll_shouldReturnAllRolesFromRepository() {
        // Given
        Role role = IdentityFixtures.aUserRole();
        when(roleRepository.findAll()).thenReturn(List.of(role));

        // When
        List<Role> roles = roleService.getAll();

        // Then
        assertThat(roles).containsExactly(role);
        verify(roleRepository).findAll();
    }

    @Test
    void delete_shouldDeleteRoleByName() {
        // When
        roleService.delete("USER");

        // Then
        verify(roleRepository).deleteById("USER");
    }
}


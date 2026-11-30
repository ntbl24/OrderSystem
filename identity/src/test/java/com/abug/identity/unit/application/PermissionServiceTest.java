package com.abug.identity.unit.application;

import com.abug.identity.application.port.in.command.PermissionCommand;
import com.abug.identity.application.port.out.PermissionRepository;
import com.abug.identity.application.usecase.PermissionService;
import com.abug.identity.domain.Permission;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PermissionServiceTest {
    @Mock
    private PermissionRepository permissionRepository;

    @InjectMocks
    private PermissionService permissionService;

    @Test
    void create_whenCommandValid_shouldSaveAndReturnPermission() {
        // Given
        var command = new PermissionCommand("READ_ORDERS", "Read customer orders");
        when(permissionRepository.save(any(Permission.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // When
        Permission created = permissionService.create(command);

        // Then
        ArgumentCaptor<Permission> captor = ArgumentCaptor.forClass(Permission.class);
        verify(permissionRepository).save(captor.capture());
        assertThat(created.getName()).isEqualTo("READ_ORDERS");
        assertThat(created.getDescription()).isEqualTo("Read customer orders");
        assertThat(captor.getValue().getName()).isEqualTo("READ_ORDERS");
    }

    @Test
    void getAll_shouldReturnPermissionsFromRepository() {
        // Given
        Permission permission = Permission.create("READ_ORDERS", "Read customer orders");
        when(permissionRepository.findAll()).thenReturn(List.of(permission));

        // When
        List<Permission> permissions = permissionService.getAll();

        // Then
        assertThat(permissions).containsExactly(permission);
    }

    @Test
    void delete_shouldDeletePermissionById() {
        // When
        permissionService.delete("READ_ORDERS");

        // Then
        verify(permissionRepository).deleteById("READ_ORDERS");
    }
}


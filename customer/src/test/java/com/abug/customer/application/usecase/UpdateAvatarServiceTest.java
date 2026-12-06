package com.abug.customer.application.usecase;

import com.abug.customer.application.port.out.CurrentUserPort;
import com.abug.customer.application.port.out.CustomerRepository;
import com.abug.customer.domain.Customer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UpdateAvatarServiceTest {
    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private CurrentUserPort currentUserPort;

    @InjectMocks
    private UpdateAvatarService updateAvatarService;

//    @Test
//    void updateAvatar_shouldChangeOnlyCurrentUsersAvatar() {
//        UUID userId = UUID.randomUUID();
//        Customer customer = Customer.create(userId, "jane", "jane@example.com");
//        when(currentUserPort.currentUserId()).thenReturn(userId);
//        when(customerRepository.findByUserId(userId)).thenReturn(Optional.of(customer));
//        when(customerRepository.save(customer)).thenReturn(customer);
//
//        Customer result = updateAvatarService.updateAvatar();
//
//        assertThat(result.getAvatar()).isEqualTo("https://cdn.example.com/avatar.png");
//        assertThat(result.getUsername()).isEqualTo("jane");
//        assertThat(result.getEmail()).isEqualTo("jane@example.com");
//        verify(customerRepository).save(customer);
//    }
}

package com.abug.customer.application.usecase;

import com.abug.customer.application.port.in.UpdateMyCustomerCommand;
import com.abug.customer.application.port.out.CurrentUserPort;
import com.abug.customer.application.port.out.CustomerRepository;
import com.abug.customer.domain.Customer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UpdateMyCustomerServiceTest {
    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private CurrentUserPort currentUserPort;

    @InjectMocks
    private UpdateMyCustomerService updateMyCustomerService;

    @Test
    void updateMyCustomer_shouldUpdatePersonalDetailsWithoutChangingIdentityFields() {
        UUID userId = UUID.randomUUID();
        Customer customer = Customer.create(userId, "jane", "jane@example.com");
        when(currentUserPort.currentUserId()).thenReturn(userId);
        when(customerRepository.findByUserId(userId)).thenReturn(Optional.of(customer));
        when(customerRepository.save(customer)).thenReturn(customer);

        Customer result = updateMyCustomerService.updateMyCustomer(new UpdateMyCustomerCommand(
                "Jane", "Doe", LocalDate.of(1990, 5, 1), "Hanoi"));

        assertThat(result.getFirstName()).isEqualTo("Jane");
        assertThat(result.getLastName()).isEqualTo("Doe");
        assertThat(result.getDob()).isEqualTo(LocalDate.of(1990, 5, 1));
        assertThat(result.getCity()).isEqualTo("Hanoi");
        assertThat(result.getUsername()).isEqualTo("jane");
        assertThat(result.getEmail()).isEqualTo("jane@example.com");
        verify(customerRepository).save(customer);
    }
}

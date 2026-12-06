package com.abug.customer.application.usecase;

import com.abug.customer.application.port.in.CreateCustomerCommand;
import com.abug.customer.application.port.out.CustomerRepository;
import com.abug.customer.common.exception.AppException;
import com.abug.customer.common.exception.ErrorCode;
import com.abug.customer.domain.Customer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreateCustomerServiceTest {
    @Mock
    private CustomerRepository customerRepository;

    @InjectMocks
    private CreateCustomerService createCustomerService;

    @Test
    void createCustomer_whenUserDoesNotHaveOne_shouldCreateCustomer() {
        UUID userId = UUID.randomUUID();
        when(customerRepository.existsByUserId(userId)).thenReturn(false);
        when(customerRepository.save(any(Customer.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Customer result = createCustomerService.createCustomer(
                new CreateCustomerCommand(userId, "jane", "jane@example.com"));

        assertThat(result.getId()).isNotNull();
        assertThat(result.getUserId()).isEqualTo(userId);
        assertThat(result.getUsername()).isEqualTo("jane");
        assertThat(result.getEmail()).isEqualTo("jane@example.com");
    }

    @Test
    void createCustomer_whenCustomerAlreadyExists_shouldThrowConflict() {
        UUID userId = UUID.randomUUID();
        when(customerRepository.existsByUserId(userId)).thenReturn(true);

        assertThatThrownBy(() -> createCustomerService.createCustomer(
                new CreateCustomerCommand(userId, "jane", "jane@example.com")))
                .isInstanceOfSatisfying(AppException.class, exception ->
                        assertThat(exception.getErrorCode()).isEqualTo(ErrorCode.CUSTOMER_ALREADY_EXISTS));

        verify(customerRepository).existsByUserId(userId);
    }
}

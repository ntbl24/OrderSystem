package com.abug.customer.application.usecase;

import com.abug.customer.application.port.in.CreateCustomerCommand;
import com.abug.customer.application.port.in.CreateCustomerUseCase;
import com.abug.customer.application.port.out.CustomerRepository;
import com.abug.customer.common.exception.AppException;
import com.abug.customer.common.exception.ErrorCode;
import com.abug.customer.domain.Customer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class CreateCustomerService implements CreateCustomerUseCase {
    private final CustomerRepository customerRepository;

    @Override
    public Customer createCustomer(CreateCustomerCommand command) {
        if (customerRepository.existsByUserId(command.userId())) {
            throw new AppException(ErrorCode.CUSTOMER_ALREADY_EXISTS);
        }
        return customerRepository.save(Customer.create(command.userId(), command.username(), command.email()));
    }
}

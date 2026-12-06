package com.abug.customer.application.usecase;

import com.abug.customer.application.port.in.UpdateMyCustomerCommand;
import com.abug.customer.application.port.in.UpdateMyCustomerUseCase;
import com.abug.customer.application.port.out.CurrentUserPort;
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
public class UpdateMyCustomerService implements UpdateMyCustomerUseCase {
    private final CustomerRepository customerRepository;
    private final CurrentUserPort currentUserPort;

    @Override
    public Customer updateMyCustomer(UpdateMyCustomerCommand command) {
        Customer customer = customerRepository.findByUserId(currentUserPort.currentUserId())
                .orElseThrow(() -> new AppException(ErrorCode.CUSTOMER_NOT_FOUND));
        customer.update(command.firstName(), command.lastName(), command.dob(), command.city());
        return customerRepository.save(customer);
    }
}

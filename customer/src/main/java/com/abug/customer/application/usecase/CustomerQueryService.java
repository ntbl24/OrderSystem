package com.abug.customer.application.usecase;

import com.abug.customer.application.port.in.CustomerQueryUseCase;
import com.abug.customer.application.port.out.CurrentUserPort;
import com.abug.customer.application.port.out.CustomerRepository;
import com.abug.customer.common.exception.AppException;
import com.abug.customer.common.exception.ErrorCode;
import com.abug.customer.domain.Customer;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomerQueryService implements CustomerQueryUseCase {
    private final CustomerRepository customerRepository;
    private final CurrentUserPort currentUserPort;

    @Override
    public Customer getCustomer(UUID customerId) {
        return customerRepository.findById(customerId)
                .orElseThrow(() -> new AppException(ErrorCode.CUSTOMER_NOT_FOUND));
    }

    @Override
    public Page<Customer> getAllCustomers(Pageable pageable) {
        return customerRepository.findAll(pageable);
    }

    @Override
    public Customer getMyCustomer() {
        return getCustomerByUserId(currentUserPort.currentUserId());
    }

    @Override
    public Page<Customer> search(String query, Pageable pageable) {
        return customerRepository.search(query, pageable);
    }

    @Override
    public Customer getCustomerByUserId(UUID userId) {
        return customerRepository.findByUserId(userId)
                .orElseThrow(() -> new AppException(ErrorCode.CUSTOMER_NOT_FOUND));
    }
}

package com.abug.customer.application.port.in;

import com.abug.customer.domain.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface CustomerQueryUseCase {
    Customer getCustomer(UUID customerId);

    Page<Customer> getAllCustomers(Pageable pageable);

    Customer getMyCustomer();

    Page<Customer> search(String query, Pageable pageable);

    Customer getCustomerByUserId(UUID userId);
}

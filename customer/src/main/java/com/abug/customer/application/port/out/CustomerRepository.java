package com.abug.customer.application.port.out;

import com.abug.customer.domain.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;
import java.util.UUID;

public interface CustomerRepository {
    Customer save(Customer customer);

    Optional<Customer> findById(UUID customerId);

    Optional<Customer> findByUserId(UUID userId);

    boolean existsByUserId(UUID userId);

    Page<Customer> findAll(Pageable pageable);

    Page<Customer> search(String query, Pageable pageable);
}

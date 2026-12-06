package com.abug.customer.infrastructure.persistence;

import com.abug.customer.application.port.out.CustomerRepository;
import com.abug.customer.common.exception.AppException;
import com.abug.customer.common.exception.ErrorCode;
import com.abug.customer.domain.Customer;
import com.abug.customer.infrastructure.persistence.repository.CustomerJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Repository
@RequiredArgsConstructor
@Transactional
public class JpaCustomerAdapter implements CustomerRepository {
    private final CustomerJpaRepository repository;

    @Override
    public Customer save(Customer customer) {
        try {
            return CustomerPersistenceMapper.domain(repository.saveAndFlush(CustomerPersistenceMapper.entity(customer)));
        } catch (DataIntegrityViolationException exception) {
            throw new AppException(ErrorCode.CUSTOMER_ALREADY_EXISTS, exception);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Customer> findById(UUID customerId) {
        return repository.findById(customerId).map(CustomerPersistenceMapper::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Customer> findByUserId(UUID userId) {
        return repository.findByUserId(userId).map(CustomerPersistenceMapper::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByUserId(UUID userId) {
        return repository.existsByUserId(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Customer> findAll(Pageable pageable) {
        return repository.findAll(pageable).map(CustomerPersistenceMapper::domain);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<Customer> search(String query, Pageable pageable) {
        return repository.search(query, pageable).map(CustomerPersistenceMapper::domain);
    }
}

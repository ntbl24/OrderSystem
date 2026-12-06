package com.abug.customer.infrastructure.persistence;

import com.abug.customer.domain.Customer;
import com.abug.customer.infrastructure.persistence.entity.CustomerEntity;

public final class CustomerPersistenceMapper {
    private CustomerPersistenceMapper() {
    }

    public static Customer domain(CustomerEntity entity) {
        return Customer.reconstitute(
                entity.getId(),
                entity.getUserId(),
                entity.getAvatar(),
                entity.getUsername(),
                entity.getEmail(),
                entity.getFirstName(),
                entity.getLastName(),
                entity.getDob(),
                entity.getCity(),
                entity.getVersion());
    }

    public static CustomerEntity entity(Customer customer) {
        return new CustomerEntity(
                customer.getId(),
                customer.getUserId(),
                customer.getAvatar(),
                customer.getUsername(),
                customer.getEmail(),
                customer.getFirstName(),
                customer.getLastName(),
                customer.getDob(),
                customer.getCity(),
                customer.getVersion());
    }
}

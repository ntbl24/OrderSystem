package com.abug.customer.application.port.in;

import com.abug.customer.domain.Customer;

public interface CreateCustomerUseCase {
    Customer createCustomer(CreateCustomerCommand command);
}

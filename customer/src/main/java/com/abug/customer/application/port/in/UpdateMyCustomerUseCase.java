package com.abug.customer.application.port.in;

import com.abug.customer.domain.Customer;

public interface UpdateMyCustomerUseCase {
    Customer updateMyCustomer(UpdateMyCustomerCommand command);
}

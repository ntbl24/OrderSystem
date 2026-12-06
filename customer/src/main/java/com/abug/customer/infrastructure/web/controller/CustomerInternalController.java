package com.abug.customer.infrastructure.web.controller;

import com.abug.customer.application.port.in.CreateCustomerCommand;
import com.abug.customer.application.port.in.CreateCustomerUseCase;
import com.abug.customer.application.port.in.CustomerQueryUseCase;
import com.abug.customer.common.response.ApiResponse;
import com.abug.customer.infrastructure.web.dto.CreateCustomerRequest;
import com.abug.customer.infrastructure.web.dto.CustomerResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/internal/customers")
@RequiredArgsConstructor
public class CustomerInternalController {
    private final CreateCustomerUseCase createCustomerUseCase;
    private final CustomerQueryUseCase customerQueryUseCase;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<CustomerResponse> createCustomer(@Valid @RequestBody CreateCustomerRequest request) {
        return ApiResponse.success(CustomerResponse.from(
                createCustomerUseCase.createCustomer(
                        new CreateCustomerCommand(request.userId(), request.username(), request.email()))));
    }

    @GetMapping("/user/{userId}")
    public ApiResponse<CustomerResponse> getCustomerByUserId(@PathVariable UUID userId) {
        return ApiResponse.success(CustomerResponse.from(customerQueryUseCase.getCustomerByUserId(userId)));
    }
}

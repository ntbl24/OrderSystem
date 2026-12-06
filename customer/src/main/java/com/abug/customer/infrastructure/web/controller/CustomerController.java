package com.abug.customer.infrastructure.web.controller;

import com.abug.customer.application.port.in.CustomerQueryUseCase;
import com.abug.customer.application.port.in.UpdateAvatarUseCase;
import com.abug.customer.application.port.in.UpdateMyCustomerCommand;
import com.abug.customer.application.port.in.UpdateMyCustomerUseCase;
import com.abug.customer.common.response.ApiResponse;
import com.abug.customer.infrastructure.web.dto.PageResponse;
import com.abug.customer.infrastructure.web.dto.CustomerResponse;
import com.abug.customer.infrastructure.web.dto.UpdateAvatarRequest;
import com.abug.customer.infrastructure.web.dto.UpdateMyCustomerRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/customers")
@RequiredArgsConstructor
@Validated
public class CustomerController {
    private final CustomerQueryUseCase customerQueryUseCase;
    private final UpdateMyCustomerUseCase updateMyCustomerUseCase;
    private final UpdateAvatarUseCase updateAvatarUseCase;

    @GetMapping("/{customerId}")
    public ApiResponse<CustomerResponse> getCustomer(@PathVariable UUID customerId) {
        return ApiResponse.success(CustomerResponse.from(customerQueryUseCase.getCustomer(customerId)));
    }

    @GetMapping
    public ApiResponse<PageResponse<CustomerResponse>> getAllCustomers(@PageableDefault(size = 20) Pageable pageable) {
        return ApiResponse.success(PageResponse.from(customerQueryUseCase.getAllCustomers(pageable), CustomerResponse::from));
    }

    @GetMapping("/me")
    public ApiResponse<CustomerResponse> getMyCustomer() {
        return ApiResponse.success(CustomerResponse.from(customerQueryUseCase.getMyCustomer()));
    }

    @PutMapping("/me")
    public ApiResponse<CustomerResponse> updateMyCustomer(@Valid @RequestBody UpdateMyCustomerRequest request) {
        return ApiResponse.success(CustomerResponse.from(updateMyCustomerUseCase.updateMyCustomer(
                new UpdateMyCustomerCommand(request.firstName(), request.lastName(), request.dob(), request.city()))));
    }

    @PutMapping("/me/avatar")
    public ApiResponse<CustomerResponse> updateAvatar(@RequestPart("file") MultipartFile file) {
        return ApiResponse.success(CustomerResponse.from(updateAvatarUseCase.updateAvatar(file)));
    }

    @GetMapping("/user/search")
    public ApiResponse<PageResponse<CustomerResponse>> search(
            @RequestParam @NotBlank String query,
            @PageableDefault(size = 20) Pageable pageable) {
        return ApiResponse.success(PageResponse.from(customerQueryUseCase.search(query.trim(), pageable), CustomerResponse::from));
    }
}

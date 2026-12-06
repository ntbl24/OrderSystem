package com.abug.customer.infrastructure.web.dto;

import com.abug.customer.domain.Customer;

import java.time.LocalDate;

public record CustomerResponse(
        String id,
        String userId,
        String avatar,
        String username,
        String email,
        String firstName,
        String lastName,
        LocalDate dob,
        String city) {
    public static CustomerResponse from(Customer customer) {
        return new CustomerResponse(
                customer.getId().toString(),
                customer.getUserId().toString(),
                customer.getAvatar(),
                customer.getUsername(),
                customer.getEmail(),
                customer.getFirstName(),
                customer.getLastName(),
                customer.getDob(),
                customer.getCity());
    }
}

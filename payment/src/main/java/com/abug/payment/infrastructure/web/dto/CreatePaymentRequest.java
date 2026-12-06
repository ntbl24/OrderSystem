package com.abug.payment.infrastructure.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreatePaymentRequest(
        @NotNull(message = "Order ID is required")
        UUID orderId,
        UUID userId,
        @Min(value = 1, message = "Amount must be positive")
        long amount,
        @NotBlank(message = "Currency code is required")
        @Size(min = 3, max = 3, message = "Currency code must be 3 characters")
        String currencyCode,
        @NotBlank(message = "Provider is required")
        String provider
) {}


package com.abug.payment.infrastructure.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record RefundPaymentRequest(
        @Min(value = 0)
        long amount,
        @NotBlank(message = "Refund reason is required")
        String reason
) {}


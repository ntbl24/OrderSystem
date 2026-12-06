package com.abug.payment.infrastructure.web.dto;

import jakarta.validation.constraints.Min;

public record CapturePaymentRequest(
        @Min(value = 1, message = "Capture amount must be positive")
        long amount
) {}


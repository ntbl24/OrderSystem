package com.abug.cart.infrastructure.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record UpdateCartItemQuantityRequest(
        @Min(value = 0, message = "Quantity must be non-negative")
        @Max(value = 100_000, message = "Quantity must not exceed 100000")
        int quantity
) {}


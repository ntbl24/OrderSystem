package com.abug.cart.infrastructure.web.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CompleteCartRequest(
        @NotNull(message = "Order ID is required")
        UUID orderId
) {}


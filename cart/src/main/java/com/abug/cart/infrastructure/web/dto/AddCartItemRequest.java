package com.abug.cart.infrastructure.web.dto;

import com.abug.cart.application.port.in.CartUseCase.AddCartItemCommand;
import com.abug.cart.domain.valueobject.VariantId;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record AddCartItemRequest(
        @NotNull(message = "Variant ID is required")
        UUID variantId,
        @Min(value = 1, message = "Quantity must be at least 1")
        @Max(value = 100_000, message = "Quantity must not exceed 100000")
        int quantity
) {
    public AddCartItemCommand toCommand() {
        return new AddCartItemCommand(VariantId.of(variantId), quantity);
    }
}


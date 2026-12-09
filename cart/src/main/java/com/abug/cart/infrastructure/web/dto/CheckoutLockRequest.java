package com.abug.cart.infrastructure.web.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;

import java.util.UUID;

public record CheckoutLockRequest(
        @NotNull UUID checkoutId,
        @NotNull UUID buyerId,
        @NotNull @PositiveOrZero Long expectedVersion,
        @PositiveOrZero long expectedTotal,
        @NotNull @Pattern(regexp = "[A-Z]{3}") String currencyCode
) {
}

package com.abug.order.infrastructure.web.dto;

import com.abug.order.application.port.in.CheckoutUseCase;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record StartCheckoutRequest(
        @NotNull UUID cartId,
        @NotNull @PositiveOrZero Long expectedVersion,
        @Positive long expectedTotal,
        @NotBlank String currencyCode,
        @NotBlank String provider,
        @Size(max = 1000) String notes
) {
    public CheckoutUseCase.Command toCommand() {
        return new CheckoutUseCase.Command(com.abug.order.domain.valueobject.CartId.of(cartId), expectedVersion, expectedTotal, currencyCode, provider, notes);
    }
}

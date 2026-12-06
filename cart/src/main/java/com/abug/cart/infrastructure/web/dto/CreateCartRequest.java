package com.abug.cart.infrastructure.web.dto;

import com.abug.cart.application.port.in.CartUseCase.CreateCartCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateCartRequest(
        @Size(min = 3, max = 3, message = "Currency code must be 3 characters")
        String currencyCode,
        @Valid
        List<AddCartItemRequest> items
) {
    public CreateCartCommand toCommand() {
        List<com.abug.cart.application.port.in.CartUseCase.AddCartItemCommand> itemCommands =
                items == null ? List.of() : items.stream().map(AddCartItemRequest::toCommand).toList();
        return new CreateCartCommand(currencyCode, itemCommands);
    }
}

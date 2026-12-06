package com.abug.cart.infrastructure.web.dto;

import com.abug.cart.application.port.in.CartUseCase.SetCartAddressCommand;
import com.abug.cart.domain.AddressType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SetCartAddressRequest(
        @NotBlank(message = "Recipient name is required")
        String recipientName,
        @NotBlank(message = "Phone is required")
        String phone,
        @NotBlank(message = "Address line is required")
        String addressLine,
        String ward,
        String district,
        @NotBlank(message = "Province is required")
        String province,
        @NotBlank(message = "Country code is required")
        @Size(min = 2, max = 2, message = "Country code must be 2-letter ISO code")
        String countryCode,
        @NotNull(message = "Address type is required")
        AddressType addressType
) {
    public SetCartAddressCommand toCommand() {
        return new SetCartAddressCommand(
                recipientName,
                phone,
                addressLine,
                ward,
                district,
                province,
                countryCode,
                addressType
        );
    }
}


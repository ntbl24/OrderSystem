package com.abug.cart.infrastructure.web.dto;

import com.abug.cart.domain.AddressType;
import com.abug.cart.domain.model.CartAddress;

import java.util.UUID;

public record CartAddressResponse(
        UUID id,
        String recipientName,
        String phone,
        String addressLine,
        String ward,
        String district,
        String province,
        String countryCode,
        AddressType addressType
) {
    public static CartAddressResponse from(CartAddress address) {
        return new CartAddressResponse(
                address.id(),
                address.recipientName(),
                address.phone(),
                address.addressLine(),
                address.ward(),
                address.district(),
                address.province(),
                address.countryCode(),
                address.addressType()
        );
    }
}


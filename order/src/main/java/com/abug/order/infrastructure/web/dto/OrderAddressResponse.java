package com.abug.order.infrastructure.web.dto;

import com.abug.order.domain.model.OrderAddress;

import java.util.UUID;

public record OrderAddressResponse(
        UUID id,
        String recipientName,
        String phone,
        String addressLine,
        String ward,
        String district,
        String province,
        String countryCode
) {
    public static OrderAddressResponse from(OrderAddress address) {
        return new OrderAddressResponse(
                address.id(),
                address.recipientName(),
                address.phone(),
                address.addressLine(),
                address.ward(),
                address.district(),
                address.province(),
                address.countryCode()
        );
    }
}


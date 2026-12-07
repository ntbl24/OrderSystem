package com.abug.cart.domain.model;

import com.abug.cart.common.exception.AppException;
import com.abug.cart.common.exception.ErrorCode;
import com.abug.cart.domain.AddressType;

import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public record CartAddress(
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
    public CartAddress {
        Objects.requireNonNull(id, "Address id cannot be null");
        recipientName = requireNonBlank(recipientName, "Recipient name is required");
        phone = requireNonBlank(phone, "Phone is required");
        addressLine = requireNonBlank(addressLine, "Address line is required");
        province = requireNonBlank(province, "Province is required");
        countryCode = normalizeCountryCode(countryCode);
        Objects.requireNonNull(addressType, "Address type is required");
    }

    public static CartAddress create(
            String recipientName,
            String phone,
            String addressLine,
            String ward,
            String district,
            String province,
            String countryCode,
            AddressType addressType
    ) {
        return new CartAddress(
                UUID.randomUUID(),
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

    private static String requireNonBlank(String value, String message) {
        if (value == null || value.isBlank()) {
            throw new AppException(ErrorCode.INVALID_INPUT, message);
        }
        return value.trim();
    }

    private static String normalizeCountryCode(String code) {
        if (code == null || code.trim().length() != 2) {
            throw new AppException(ErrorCode.INVALID_INPUT, "Country code must be 2-letter ISO code");
        }
        return code.trim().toUpperCase(Locale.ROOT);
    }
}


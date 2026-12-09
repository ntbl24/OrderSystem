package com.abug.order.domain.model;

import com.abug.order.common.exception.AppException;
import com.abug.order.common.exception.ErrorCode;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

public record OrderAddress(
        UUID id,
        String recipientName,
        String phone,
        String addressLine,
        String ward,
        String district,
        String province,
        String countryCode,
        Instant createdAt
) {
    public OrderAddress {
        Objects.requireNonNull(id, "Address id cannot be null");
        recipientName = requireNonBlank(recipientName, "Recipient name is required");
        phone = requireNonBlank(phone, "Phone is required");
        addressLine = requireNonBlank(addressLine, "Address line is required");
        province = requireNonBlank(province, "Province is required");
        countryCode = normalizeCountryCode(countryCode);
        createdAt = createdAt == null ? Instant.now() : createdAt;
    }

    public static OrderAddress create(
            String recipientName,
            String phone,
            String addressLine,
            String ward,
            String district,
            String province,
            String countryCode,
            Instant now
    ) {
        return new OrderAddress(
                UUID.randomUUID(),
                recipientName,
                phone,
                addressLine,
                ward,
                district,
                province,
                countryCode,
                now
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


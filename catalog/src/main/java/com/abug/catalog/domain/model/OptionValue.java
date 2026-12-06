package com.abug.catalog.domain.model;

import com.abug.catalog.domain.exception.BusinessRuleViolationException;
import com.abug.catalog.domain.valueobject.OptionValueId;
import java.util.Objects;
import java.util.UUID;

public record OptionValue(OptionValueId id, String value, int position) {
    public OptionValue {
        Objects.requireNonNull(id, "Option value id is required");
        if (value == null || value.isBlank()) {
            throw new BusinessRuleViolationException("Option value is required");
        }
        value = value.trim();

        if (position < 0) {
            throw new BusinessRuleViolationException(
                    "Position cannot be negative"
            );
        }
    }

    public static OptionValue create(String value, int position) {
        return new OptionValue(OptionValueId.of(UUID.randomUUID()), value, position);
    }
}

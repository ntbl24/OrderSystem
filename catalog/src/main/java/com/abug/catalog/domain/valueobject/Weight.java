package com.abug.catalog.domain.valueobject;

import com.abug.catalog.domain.exception.BusinessRuleViolationException;

public record Weight(Double value) {
    public Weight {
        if (value != null && value < 0) {
            throw new BusinessRuleViolationException("Weight must not be negative");
        }
    }

    public static Weight ofNullable(Double value) {
        return value == null ? null : new Weight(value);
    }
}


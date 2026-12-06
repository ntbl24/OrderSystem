package com.abug.catalog.domain.valueobject;

import com.abug.catalog.domain.exception.BusinessRuleViolationException;

public record Sku(String value) {
    public Sku {
        if (value == null || value.isBlank()) {
            throw new BusinessRuleViolationException("SKU is required");
        }
        value = value.trim();
    }

    public static Sku of(String value) {
        return new Sku(value);
    }

    @Override
    public String toString() {
        return value;
    }
}


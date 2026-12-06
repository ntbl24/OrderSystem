package com.abug.catalog.domain.valueobject;

import com.abug.catalog.domain.exception.BusinessRuleViolationException;
import java.math.BigDecimal;

public record Price(BigDecimal amount) {
    public Price {
        if (amount == null || amount.signum() < 0) {
            throw new BusinessRuleViolationException("Price must not be negative");
        }
    }

    public static Price of(BigDecimal amount) {
        return new Price(amount);
    }
}


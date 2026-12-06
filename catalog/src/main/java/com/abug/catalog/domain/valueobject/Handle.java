package com.abug.catalog.domain.valueobject;

import com.abug.catalog.domain.exception.BusinessRuleViolationException;
import java.util.regex.Pattern;

public record Handle(String value) {
    private static final Pattern SLUG_PATTERN = Pattern.compile("[a-z0-9]+(?:-[a-z0-9]+)*");

    public Handle {
        if (value == null || !SLUG_PATTERN.matcher(value).matches()) {
            throw new BusinessRuleViolationException("Handle must be a URL-friendly slug");
        }
    }

    public static Handle of(String value) {
        return new Handle(value);
    }

    @Override
    public String toString() {
        return value;
    }
}


package com.abug.catalog.domain.valueobject;

import java.util.Objects;
import java.util.UUID;

public record VariantId(UUID value) {
    public VariantId {
        Objects.requireNonNull(value, "VariantId must not be null");
    }

    public static VariantId of(UUID value) {
        return new VariantId(value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}


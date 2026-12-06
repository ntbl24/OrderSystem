package com.abug.order.domain.valueobject;

import java.util.Objects;
import java.util.UUID;

public record VariantId(UUID value) {
    public VariantId {
        Objects.requireNonNull(value, "VariantId value cannot be null");
    }

    public static VariantId generate() {
        return new VariantId(UUID.randomUUID());
    }

    public static VariantId of(String value) {
        return new VariantId(UUID.fromString(value));
    }

    public static VariantId of(UUID value) {
        return new VariantId(value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}


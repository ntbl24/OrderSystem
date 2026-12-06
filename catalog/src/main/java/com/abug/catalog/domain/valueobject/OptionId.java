package com.abug.catalog.domain.valueobject;

import java.util.Objects;
import java.util.UUID;

public record OptionId(UUID value) {
    public OptionId {
        Objects.requireNonNull(value, "OptionId must not be null");
    }

    public static OptionId of(UUID value) {
        return new OptionId(value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}


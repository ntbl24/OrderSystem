package com.abug.catalog.domain.valueobject;

import java.util.Objects;
import java.util.UUID;

public record OptionValueId(UUID value) {
    public OptionValueId {
        Objects.requireNonNull(value, "OptionValueId must not be null");
    }

    public static OptionValueId of(UUID value) {
        return new OptionValueId(value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}


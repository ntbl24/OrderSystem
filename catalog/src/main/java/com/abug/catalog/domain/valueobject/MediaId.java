package com.abug.catalog.domain.valueobject;

import java.util.Objects;
import java.util.UUID;

public record MediaId(UUID value) {
    public MediaId {
        Objects.requireNonNull(value, "MediaId must not be null");
    }

    public static MediaId of(UUID value) {
        return new MediaId(value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}


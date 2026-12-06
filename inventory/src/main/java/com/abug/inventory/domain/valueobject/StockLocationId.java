package com.abug.inventory.domain.valueobject;

import java.util.Objects;
import java.util.UUID;

public record StockLocationId(UUID value) {
    public StockLocationId {
        Objects.requireNonNull(value, "StockLocationId must not be null");
    }

    public static StockLocationId generate() {
        return new StockLocationId(UUID.randomUUID());
    }

    public static StockLocationId of(String value) {
        return new StockLocationId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}


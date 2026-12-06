package com.abug.inventory.domain.valueobject;

import java.util.Objects;
import java.util.UUID;

public record InventoryItemId(UUID value) {
    public InventoryItemId {
        Objects.requireNonNull(value, "InventoryItemId must not be null");
    }

    public static InventoryItemId generate() {
        return new InventoryItemId(UUID.randomUUID());
    }

    public static InventoryItemId of(String value) {
        return new InventoryItemId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}


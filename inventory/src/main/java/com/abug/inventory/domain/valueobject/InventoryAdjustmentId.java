package com.abug.inventory.domain.valueobject;

import java.util.Objects;
import java.util.UUID;

public record InventoryAdjustmentId(UUID value) {
    public InventoryAdjustmentId {
        Objects.requireNonNull(value, "InventoryAdjustmentId must not be null");
    }

    public static InventoryAdjustmentId generate() {
        return new InventoryAdjustmentId(UUID.randomUUID());
    }

    public static InventoryAdjustmentId of(String value) {
        return new InventoryAdjustmentId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}


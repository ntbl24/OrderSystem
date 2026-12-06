package com.abug.inventory.domain.valueobject;

import java.util.Objects;
import java.util.UUID;

public record InventoryLevelId(UUID value) {
    public InventoryLevelId {
        Objects.requireNonNull(value, "InventoryLevelId must not be null");
    }

    public static InventoryLevelId generate() {
        return new InventoryLevelId(UUID.randomUUID());
    }

    public static InventoryLevelId of(String value) {
        return new InventoryLevelId(UUID.fromString(value));
    }

    @Override
    public String toString() {
        return value.toString();
    }
}


package com.abug.fulfillment.domain;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

public record FulfillmentId(UUID value) {
    public FulfillmentId {
        Objects.requireNonNull(value, "FulfillmentId value cannot be null");
    }

    public static FulfillmentId generate() {
        return new FulfillmentId(UUID.randomUUID());
    }

    public static FulfillmentId of(String value) {
        Objects.requireNonNull(value, "FulfillmentId value cannot be null");
        try {
            return new FulfillmentId(UUID.fromString(value));
        } catch (IllegalArgumentException e) {
            return new FulfillmentId(UUID.nameUUIDFromBytes(value.getBytes(StandardCharsets.UTF_8)));
        }
    }

    public static FulfillmentId of(UUID value) {
        return new FulfillmentId(value);
    }

    @Override
    public String toString() {
        return value.toString();
    }
}

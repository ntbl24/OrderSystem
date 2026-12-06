package com.abug.inventory.domain.model;

import com.abug.inventory.domain.exception.BusinessRuleViolationException;
import com.abug.inventory.domain.valueobject.Address;
import com.abug.inventory.domain.valueobject.StockLocationId;
import java.time.Instant;
import java.util.Objects;

public class StockLocation {
    private final StockLocationId id;
    private String name;
    private Address address;
    private boolean isDefault;
    private boolean isActive;
    private Long version;
    private final Instant createdAt;
    private Instant updatedAt;

    private StockLocation(
            StockLocationId id,
            String name,
            Address address,
            boolean isDefault,
            boolean isActive,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.name = validateName(name);
        this.address = address != null ? address : Address.empty();
        this.isDefault = isDefault;
        this.isActive = isActive;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static StockLocation create(String name, Address address, boolean isDefault, Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        return new StockLocation(
                StockLocationId.generate(),
                name,
                address,
                isDefault,
                true,
                null,
                now,
                now
        );
    }

    public static StockLocation reconstitute(
            StockLocationId id,
            String name,
            Address address,
            boolean isDefault,
            boolean isActive,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        return new StockLocation(id, name, address, isDefault, isActive, version, createdAt, updatedAt);
    }

    public void updateDetails(String name, Address address, Instant now) {
        this.name = validateName(name);
        this.address = address != null ? address : Address.empty();
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void markAsDefault(Instant now) {
        if (!this.isActive) {
            throw new BusinessRuleViolationException("Inactive location cannot be set as default");
        }
        this.isDefault = true;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void unmarkDefault(Instant now) {
        this.isDefault = false;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void activate(Instant now) {
        this.isActive = true;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void deactivate(Instant now) {
        if (this.isDefault) {
            throw new BusinessRuleViolationException("Default stock location cannot be deactivated or deleted");
        }
        this.isActive = false;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void ensureUsableForStockOperations() {
        if (!this.isActive) {
            throw new BusinessRuleViolationException("Stock location " + id + " is inactive");
        }
    }

    private static String validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new BusinessRuleViolationException("Stock location name must not be blank");
        }
        return name.trim();
    }

    public StockLocationId id() { return id; }
    public String name() { return name; }
    public Address address() { return address; }
    public boolean isDefault() { return isDefault; }
    public boolean isActive() { return isActive; }
    public Long version() { return version; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
}


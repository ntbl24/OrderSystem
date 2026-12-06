package com.abug.inventory.domain.model;

import com.abug.inventory.domain.exception.BusinessRuleViolationException;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.UnitOfMeasure;
import java.time.Instant;
import java.util.Objects;

public class InventoryItem {
    private final InventoryItemId id;
    private String sku;
    private String title;
    private boolean requiresShipping;
    private UnitOfMeasure unitOfMeasure;
    private Long version;
    private final Instant createdAt;
    private Instant updatedAt;

    private InventoryItem(
            InventoryItemId id,
            String sku,
            String title,
            boolean requiresShipping,
            UnitOfMeasure unitOfMeasure,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.sku = validateSku(sku);
        this.title = validateTitle(title);
        this.requiresShipping = requiresShipping;
        this.unitOfMeasure = unitOfMeasure != null ? unitOfMeasure : UnitOfMeasure.EACH;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static InventoryItem create(
            String sku,
            String title,
            boolean requiresShipping,
            UnitOfMeasure unitOfMeasure,
            Instant now
    ) {
        Objects.requireNonNull(now, "now must not be null");
        return new InventoryItem(
                InventoryItemId.generate(),
                sku,
                title,
                requiresShipping,
                unitOfMeasure,
                null,
                now,
                now
        );
    }

    public static InventoryItem reconstitute(
            InventoryItemId id,
            String sku,
            String title,
            boolean requiresShipping,
            UnitOfMeasure unitOfMeasure,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        return new InventoryItem(id, sku, title, requiresShipping, unitOfMeasure, version, createdAt, updatedAt);
    }

    /**
     * BR-I12: SKU and title originate from Catalog and are updated only via Catalog sync/events.
     */
    public void syncFromCatalog(String sku, String title, Instant now) {
        this.sku = validateSku(sku);
        this.title = validateTitle(title);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void updateShippingAndUnit(boolean requiresShipping, UnitOfMeasure unitOfMeasure, Instant now) {
        this.requiresShipping = requiresShipping;
        this.unitOfMeasure = Objects.requireNonNull(unitOfMeasure, "unitOfMeasure must not be null");
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    private static String validateSku(String sku) {
        if (sku == null || sku.isBlank()) {
            throw new BusinessRuleViolationException("SKU must not be blank");
        }
        return sku.trim();
    }

    private static String validateTitle(String title) {
        if (title == null || title.isBlank()) {
            throw new BusinessRuleViolationException("Inventory item title must not be blank");
        }
        return title.trim();
    }

    public InventoryItemId id() { return id; }
    public String sku() { return sku; }
    public String title() { return title; }
    public boolean requiresShipping() { return requiresShipping; }
    public UnitOfMeasure unitOfMeasure() { return unitOfMeasure; }
    public Long version() { return version; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
}


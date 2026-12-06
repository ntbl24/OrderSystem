package com.abug.inventory.domain.model;

import com.abug.inventory.domain.exception.BusinessRuleViolationException;
import com.abug.inventory.domain.exception.InsufficientStockException;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.InventoryLevelId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import java.time.Instant;
import java.util.Objects;

public class InventoryLevel {
    private final InventoryLevelId id;
    private final InventoryItemId inventoryItemId;
    private final StockLocationId locationId;
    private int stockedQuantity;
    private int reservedQuantity;
    private int incomingQuantity;
    private int lowStockThreshold;
    private Long version;
    private final Instant createdAt;
    private Instant updatedAt;

    private InventoryLevel(
            InventoryLevelId id,
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
            int stockedQuantity,
            int reservedQuantity,
            int incomingQuantity,
            int lowStockThreshold,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.inventoryItemId = Objects.requireNonNull(inventoryItemId, "inventoryItemId must not be null");
        this.locationId = Objects.requireNonNull(locationId, "locationId must not be null");
        if (stockedQuantity < 0 || reservedQuantity < 0 || incomingQuantity < 0 || lowStockThreshold < 0) {
            throw new BusinessRuleViolationException("Inventory quantities and threshold must not be negative");
        }
        this.stockedQuantity = stockedQuantity;
        this.reservedQuantity = reservedQuantity;
        this.incomingQuantity = incomingQuantity;
        this.lowStockThreshold = lowStockThreshold;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static InventoryLevel create(
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
            int initialStockedQuantity,
            int incomingQuantity,
            int lowStockThreshold,
            Instant now
    ) {
        Objects.requireNonNull(now, "now must not be null");
        return new InventoryLevel(
                InventoryLevelId.generate(),
                inventoryItemId,
                locationId,
                initialStockedQuantity,
                0,
                incomingQuantity,
                lowStockThreshold,
                null,
                now,
                now
        );
    }

    public static InventoryLevel reconstitute(
            InventoryLevelId id,
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
            int stockedQuantity,
            int reservedQuantity,
            int incomingQuantity,
            int lowStockThreshold,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        return new InventoryLevel(
                id,
                inventoryItemId,
                locationId,
                stockedQuantity,
                reservedQuantity,
                incomingQuantity,
                lowStockThreshold,
                version,
                createdAt,
                updatedAt
        );
    }

    public int availableQuantity() {
        return stockedQuantity - reservedQuantity;
    }

    public boolean isLowStock() {
        return lowStockThreshold > 0 && availableQuantity() <= lowStockThreshold;
    }

    public boolean isOutOfStock() {
        return availableQuantity() <= 0;
    }

    public void reserve(int quantity, boolean allowBackorder, Instant now) {
        if (quantity <= 0) {
            throw new BusinessRuleViolationException("Reserve quantity must be positive");
        }
        if (!allowBackorder && availableQuantity() < quantity) {
            throw new InsufficientStockException(
                    "Insufficient available stock for item " + inventoryItemId + " at location " + locationId);
        }
        this.reservedQuantity = Math.addExact(this.reservedQuantity, quantity);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void release(int quantity, Instant now) {
        if (quantity <= 0 || this.reservedQuantity < quantity) {
            throw new BusinessRuleViolationException("Invalid release quantity: " + quantity);
        }
        this.reservedQuantity -= quantity;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void fulfill(int quantity, Instant now) {
        if (quantity <= 0 || this.reservedQuantity < quantity || this.stockedQuantity < quantity) {
            throw new BusinessRuleViolationException("Invalid fulfill quantity: " + quantity);
        }
        this.reservedQuantity -= quantity;
        this.stockedQuantity -= quantity;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void restock(int quantity, Instant now) {
        if (quantity <= 0) {
            throw new BusinessRuleViolationException("Restock quantity must be positive");
        }
        this.stockedQuantity = Math.addExact(this.stockedQuantity, quantity);
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    /**
     * BR-I11: stockedQuantity cannot be reduced below reservedQuantity without handling reservations.
     */
    public void adjustStocked(int delta, Instant now) {
        int nextStocked = Math.addExact(this.stockedQuantity, delta);
        if (nextStocked < 0) {
            throw new BusinessRuleViolationException("Stocked quantity cannot become negative");
        }
        if (nextStocked < this.reservedQuantity) {
            throw new BusinessRuleViolationException(
                    "Stocked quantity (" + nextStocked + ") cannot be reduced below reserved quantity (" + reservedQuantity + ")");
        }
        this.stockedQuantity = nextStocked;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void setIncomingQuantity(int incomingQuantity, Instant now) {
        if (incomingQuantity < 0) {
            throw new BusinessRuleViolationException("Incoming quantity cannot be negative");
        }
        this.incomingQuantity = incomingQuantity;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public void setLowStockThreshold(int lowStockThreshold, Instant now) {
        if (lowStockThreshold < 0) {
            throw new BusinessRuleViolationException("Low stock threshold cannot be negative");
        }
        this.lowStockThreshold = lowStockThreshold;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public InventoryLevelId id() { return id; }
    public InventoryItemId inventoryItemId() { return inventoryItemId; }
    public StockLocationId locationId() { return locationId; }
    public int stockedQuantity() { return stockedQuantity; }
    public int reservedQuantity() { return reservedQuantity; }
    public int incomingQuantity() { return incomingQuantity; }
    public int lowStockThreshold() { return lowStockThreshold; }
    public Long version() { return version; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
}


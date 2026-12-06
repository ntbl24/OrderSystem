package com.abug.inventory.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "inventory_levels",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_inventory_level_item_loc",
                columnNames = {"inventory_item_id", "location_id"}
        ),
        indexes = {
                @Index(name = "idx_inventory_level_item", columnList = "inventory_item_id"),
                @Index(name = "idx_inventory_level_location", columnList = "location_id")
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InventoryLevelEntity {
    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "inventory_item_id", nullable = false, updatable = false)
    private UUID inventoryItemId;

    @Column(name = "location_id", nullable = false, updatable = false)
    private UUID locationId;

    @Column(name = "stocked_quantity", nullable = false)
    private int stockedQuantity;

    @Column(name = "reserved_quantity", nullable = false)
    private int reservedQuantity;

    @Column(name = "incoming_quantity", nullable = false)
    private int incomingQuantity;

    @Column(name = "low_stock_threshold", nullable = false)
    private int lowStockThreshold;

    @Version
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public InventoryLevelEntity(
            UUID id,
            UUID inventoryItemId,
            UUID locationId,
            int stockedQuantity,
            int reservedQuantity,
            int incomingQuantity,
            int lowStockThreshold,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.inventoryItemId = inventoryItemId;
        this.locationId = locationId;
        this.stockedQuantity = stockedQuantity;
        this.reservedQuantity = reservedQuantity;
        this.incomingQuantity = incomingQuantity;
        this.lowStockThreshold = lowStockThreshold;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void updateFrom(
            int stockedQuantity,
            int reservedQuantity,
            int incomingQuantity,
            int lowStockThreshold,
            Instant updatedAt
    ) {
        this.stockedQuantity = stockedQuantity;
        this.reservedQuantity = reservedQuantity;
        this.incomingQuantity = incomingQuantity;
        this.lowStockThreshold = lowStockThreshold;
        this.updatedAt = updatedAt;
    }
}


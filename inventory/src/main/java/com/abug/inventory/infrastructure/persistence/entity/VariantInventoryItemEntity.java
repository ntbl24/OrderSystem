package com.abug.inventory.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(
        name = "variant_inventory_items",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_variant_inventory_item",
                columnNames = {"variant_id", "inventory_item_id"}
        ),
        indexes = @Index(name = "idx_variant_inventory_variant_id", columnList = "variant_id")
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VariantInventoryItemEntity {
    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "variant_id", nullable = false, updatable = false)
    private UUID variantId;

    @Column(name = "inventory_item_id", nullable = false, updatable = false)
    private UUID inventoryItemId;

    @Column(name = "required_quantity", nullable = false)
    private int requiredQuantity;

    public VariantInventoryItemEntity(UUID id, UUID variantId, UUID inventoryItemId, int requiredQuantity) {
        this.id = id;
        this.variantId = variantId;
        this.inventoryItemId = inventoryItemId;
        this.requiredQuantity = requiredQuantity;
    }
}


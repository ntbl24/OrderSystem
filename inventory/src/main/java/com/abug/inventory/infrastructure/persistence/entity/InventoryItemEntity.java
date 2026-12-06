package com.abug.inventory.infrastructure.persistence.entity;

import com.abug.inventory.domain.valueobject.UnitOfMeasure;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "inventory_items")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class InventoryItemEntity {
    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false, unique = true, length = 100)
    private String sku;

    @Column(nullable = false, length = 255)
    private String title;

    @Column(name = "requires_shipping", nullable = false)
    private boolean requiresShipping;

    @Enumerated(EnumType.STRING)
    @Column(name = "unit_of_measure", nullable = false, length = 32)
    private UnitOfMeasure unitOfMeasure;

    @Version
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public InventoryItemEntity(
            UUID id,
            String sku,
            String title,
            boolean requiresShipping,
            UnitOfMeasure unitOfMeasure,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.sku = sku;
        this.title = title;
        this.requiresShipping = requiresShipping;
        this.unitOfMeasure = unitOfMeasure;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void updateFrom(String sku, String title, boolean requiresShipping, UnitOfMeasure unitOfMeasure, Instant updatedAt) {
        this.sku = sku;
        this.title = title;
        this.requiresShipping = requiresShipping;
        this.unitOfMeasure = unitOfMeasure;
        this.updatedAt = updatedAt;
    }
}


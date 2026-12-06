package com.abug.inventory.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "stock_locations")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StockLocationEntity {
    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false, unique = true, length = 150)
    private String name;

    @Embedded
    private AddressEmbeddable address;

    @Column(name = "is_default", nullable = false)
    private boolean isDefault;

    @Column(name = "is_active", nullable = false)
    private boolean isActive;

    @Version
    private Long version;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public StockLocationEntity(
            UUID id,
            String name,
            AddressEmbeddable address,
            boolean isDefault,
            boolean isActive,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = id;
        this.name = name;
        this.address = address;
        this.isDefault = isDefault;
        this.isActive = isActive;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public void updateFrom(String name, AddressEmbeddable address, boolean isDefault, boolean isActive, Instant updatedAt) {
        this.name = name;
        this.address = address;
        this.isDefault = isDefault;
        this.isActive = isActive;
        this.updatedAt = updatedAt;
    }
}


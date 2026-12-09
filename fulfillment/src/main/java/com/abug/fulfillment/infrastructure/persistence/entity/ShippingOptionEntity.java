package com.abug.fulfillment.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "shipping_option")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShippingOptionEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(nullable = false, unique = true, length = 64)
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "provider_id", nullable = false, length = 64)
    private String providerId;

    @Column(name = "delivery_type", nullable = false, length = 32)
    private String deliveryType = "SHIPPING";

    @Column(name = "price_type", nullable = false, length = 32)
    private String priceType = "FLAT";

    @Column(name = "is_enabled", nullable = false)
    private boolean enabled = true;

    @Column(name = "estimated_days_min")
    private Integer estimatedDaysMin;

    @Column(name = "estimated_days_max")
    private Integer estimatedDaysMax;

    @Column(columnDefinition = "TEXT")
    private String metadata;

    @Version
    private Long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static ShippingOptionEntity create(
            String code,
            String name,
            String description,
            String providerId,
            String deliveryType,
            String priceType,
            boolean enabled,
            Integer estimatedDaysMin,
            Integer estimatedDaysMax,
            String metadata) {
        ShippingOptionEntity entity = new ShippingOptionEntity();
        entity.id = UUID.randomUUID();
        entity.code = code;
        entity.name = name;
        entity.description = description;
        entity.providerId = providerId;
        entity.deliveryType = deliveryType != null ? deliveryType : "SHIPPING";
        entity.priceType = priceType != null ? priceType : "FLAT";
        entity.enabled = enabled;
        entity.estimatedDaysMin = estimatedDaysMin;
        entity.estimatedDaysMax = estimatedDaysMax;
        entity.metadata = metadata;
        return entity;
    }
}


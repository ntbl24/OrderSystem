package com.abug.fulfillment.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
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
@Table(name = "shipping_rate", indexes = {
        @Index(name = "idx_shipping_rate_lookup", columnList = "shipping_option_id, country_code, is_enabled")
})
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShippingRateEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "shipping_option_id", nullable = false)
    private UUID shippingOptionId;

    @Column(name = "country_code", nullable = false, length = 8)
    private String countryCode;

    @Column(name = "province_code", length = 64)
    private String provinceCode;

    @Column(name = "origin_location_id")
    private UUID originLocationId;

    @Column(nullable = false)
    private long amount;

    @Column(name = "currency_code", nullable = false, length = 3)
    private String currencyCode;

    @Column(name = "min_order_amount")
    private Long minOrderAmount;

    @Column(name = "max_order_amount")
    private Long maxOrderAmount;

    @Column(name = "is_enabled", nullable = false)
    private boolean enabled = true;

    @Version
    private Long version;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static ShippingRateEntity create(
            UUID shippingOptionId,
            String countryCode,
            String provinceCode,
            UUID originLocationId,
            long amount,
            String currencyCode,
            Long minOrderAmount,
            Long maxOrderAmount,
            boolean enabled) {
        ShippingRateEntity entity = new ShippingRateEntity();
        entity.id = UUID.randomUUID();
        entity.shippingOptionId = shippingOptionId;
        entity.countryCode = countryCode;
        entity.provinceCode = provinceCode;
        entity.originLocationId = originLocationId;
        entity.amount = amount;
        entity.currencyCode = currencyCode;
        entity.minOrderAmount = minOrderAmount;
        entity.maxOrderAmount = maxOrderAmount;
        entity.enabled = enabled;
        return entity;
    }
}


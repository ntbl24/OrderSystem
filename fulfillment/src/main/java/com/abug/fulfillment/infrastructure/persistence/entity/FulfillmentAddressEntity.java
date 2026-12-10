package com.abug.fulfillment.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

@Entity
@Table(name = "fulfillment_address")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FulfillmentAddressEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "recipient_name", nullable = false, length = 150)
    private String recipientName;

    @Column(nullable = false, length = 32)
    private String phone;

    @Column(name = "address_line", nullable = false, length = 255)
    private String addressLine;

    @Column(length = 120)
    private String ward;

    @Column(length = 120)
    private String district;

    @Column(nullable = false, length = 120)
    private String province;

    @Column(name = "country_code", nullable = false, length = 8)
    private String countryCode;

    @Column(name = "postal_code", length = 32)
    private String postalCode;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static FulfillmentAddressEntity create(
            String recipientName,
            String phone,
            String addressLine,
            String ward,
            String district,
            String province,
            String countryCode,
            String postalCode) {
        FulfillmentAddressEntity entity = new FulfillmentAddressEntity();
        entity.id = UUID.randomUUID();
        entity.recipientName = recipientName;
        entity.phone = phone;
        entity.addressLine = addressLine;
        entity.ward = ward;
        entity.district = district;
        entity.province = province;
        entity.countryCode = countryCode;
        entity.postalCode = postalCode;
        return entity;
    }
}


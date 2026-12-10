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
@Table(name = "fulfillment_origin_address")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FulfillmentOriginAddressEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "location_id", nullable = false)
    private UUID locationId;

    @Column(name = "location_code", nullable = false, length = 64)
    private String locationCode;

    @Column(name = "location_name", nullable = false, length = 150)
    private String locationName;

    @Column(name = "contact_name", length = 150)
    private String contactName;

    @Column(length = 32)
    private String phone;

    @Column(name = "address_line", length = 255)
    private String addressLine;

    @Column(length = 120)
    private String ward;

    @Column(length = 120)
    private String district;

    @Column(length = 120)
    private String province;

    @Column(name = "country_code", length = 8)
    private String countryCode;

    @Column(name = "postal_code", length = 32)
    private String postalCode;

    @Column(name = "snapshot_version")
    private Long snapshotVersion;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    public static FulfillmentOriginAddressEntity create(
            UUID locationId,
            String locationCode,
            String locationName,
            String contactName,
            String phone,
            String addressLine,
            String ward,
            String district,
            String province,
            String countryCode,
            String postalCode,
            Long snapshotVersion) {
        FulfillmentOriginAddressEntity entity = new FulfillmentOriginAddressEntity();
        entity.id = UUID.randomUUID();
        entity.locationId = locationId;
        entity.locationCode = locationCode;
        entity.locationName = locationName;
        entity.contactName = contactName;
        entity.phone = phone;
        entity.addressLine = addressLine;
        entity.ward = ward;
        entity.district = district;
        entity.province = province;
        entity.countryCode = countryCode;
        entity.postalCode = postalCode;
        entity.snapshotVersion = snapshotVersion;
        return entity;
    }
}


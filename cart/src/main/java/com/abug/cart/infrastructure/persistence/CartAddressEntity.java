package com.abug.cart.infrastructure.persistence;

import com.abug.cart.domain.AddressType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Table(
        name = "cart_address",
        indexes = {
                @Index(name = "idx_cart_address_cart_id", columnList = "cart_id")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_cart_address_cart_type", columnNames = {"cart_id", "address_type"})
        }
)
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CartAddressEntity {
    @Id
    @Column(updatable = false, nullable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cart_id", nullable = false)
    private CartEntity cart;

    @Column(name = "recipient_name", nullable = false)
    private String recipientName;

    @Column(name = "phone", nullable = false)
    private String phone;

    @Column(name = "address_line", nullable = false)
    private String addressLine;

    @Column(name = "ward")
    private String ward;

    @Column(name = "district")
    private String district;

    @Column(name = "province", nullable = false)
    private String province;

    @Column(name = "country_code", nullable = false, length = 2)
    private String countryCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "address_type", nullable = false, length = 16)
    private AddressType addressType;

    CartAddressEntity(
            UUID id,
            String recipientName,
            String phone,
            String addressLine,
            String ward,
            String district,
            String province,
            String countryCode,
            AddressType addressType
    ) {
        this.id = id;
        this.recipientName = recipientName;
        this.phone = phone;
        this.addressLine = addressLine;
        this.ward = ward;
        this.district = district;
        this.province = province;
        this.countryCode = countryCode;
        this.addressType = addressType;
    }

    void attachTo(CartEntity cart) {
        this.cart = cart;
    }
}


package com.abug.inventory.infrastructure.persistence.entity;

import com.abug.inventory.domain.valueobject.Address;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Embeddable
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class AddressEmbeddable {
    @Column(name = "street", length = 255)
    private String street;

    @Column(name = "city", length = 100)
    private String city;

    @Column(name = "state", length = 100)
    private String state;

    @Column(name = "country", length = 100)
    private String country;

    @Column(name = "postal_code", length = 32)
    private String postalCode;

    public static AddressEmbeddable from(Address address) {
        if (address == null) {
            return new AddressEmbeddable(null, null, null, null, null);
        }
        return new AddressEmbeddable(
                address.street(),
                address.city(),
                address.state(),
                address.country(),
                address.postalCode()
        );
    }

    public Address toDomain() {
        return new Address(street, city, state, country, postalCode);
    }
}


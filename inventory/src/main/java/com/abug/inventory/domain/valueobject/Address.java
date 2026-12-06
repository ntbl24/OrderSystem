package com.abug.inventory.domain.valueobject;

public record Address(
        String street,
        String city,
        String state,
        String country,
        String postalCode
) {
    public static Address empty() {
        return new Address(null, null, null, null, null);
    }
}


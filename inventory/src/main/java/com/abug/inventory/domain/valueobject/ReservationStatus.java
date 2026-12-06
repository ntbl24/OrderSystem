package com.abug.inventory.domain.valueobject;

public enum ReservationStatus {
    ACTIVE,
    PARTIALLY_FULFILLED,
    CONSUMED,
    RELEASED,
    EXPIRED;

    public boolean isOpen() {
        return this == ACTIVE || this == PARTIALLY_FULFILLED;
    }
}


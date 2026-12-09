package com.abug.fulfillment.application.port.out;

import java.util.UUID;

public interface InventoryGateway {

    void consumeReservation(UUID reservationId, int quantity, String idempotencyReferenceId, String note);

    boolean isLocationActive(UUID locationId);
}


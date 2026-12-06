package com.abug.inventory.application.port.in;

import com.abug.inventory.domain.model.InventoryLevel;
import com.abug.inventory.domain.model.Reservation;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.ReservationId;
import com.abug.inventory.domain.valueobject.StockLocationId;
import java.time.Instant;
import java.util.List;

public interface ReservationUseCase {
    List<Reservation> reserve(ReserveStockCommand command);
    void releaseByReference(ReleaseByReferenceCommand command);
    Reservation releaseById(ReservationId reservationId, String note);
    Reservation fulfill(FulfillReservationCommand command);
    void settle(SettleStockCommand command);
    InventoryLevel restock(RestockCommand command);
    Reservation updateManualReservation(UpdateManualReservationCommand command);
    int expireOverdueReservations();
    List<Reservation> listByReferenceId(String referenceId);
    Reservation getReservation(ReservationId reservationId);

    record ReserveStockCommand(
            String referenceId,
            StockLocationId locationId,
            boolean allowBackorder,
            Instant expiresAt,
            String description,
            List<ReserveLine> lines
    ) {}

    record ReserveLine(
            String targetId,
            int quantity,
            String lineItemId
    ) {}

    record ReleaseByReferenceCommand(String referenceId, String note) {}

    record FulfillReservationCommand(
            ReservationId reservationId,
            int quantity,
            String referenceId,
            String note
    ) {}

    record SettleStockCommand(
            String referenceId,
            SettleAction action,
            List<SettleLine> lines
    ) {}

    enum SettleAction {
        CONSUMED,
        RELEASED,
        RETURNED
    }

    record SettleLine(String targetId, int quantity) {}

    record RestockCommand(
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
            int quantity,
            boolean sellable,
            String referenceId,
            String note
    ) {}

    record UpdateManualReservationCommand(
            ReservationId reservationId,
            int newQuantity,
            String description,
            String note
    ) {}
}


package com.abug.inventory.application.port.out;

import com.abug.inventory.domain.model.Reservation;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.ReservationId;
import com.abug.inventory.domain.valueobject.ReservationStatus;
import com.abug.inventory.domain.valueobject.StockLocationId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository {
    Reservation save(Reservation reservation);
    Optional<Reservation> findById(ReservationId id);
    List<Reservation> findByReferenceId(String referenceId);
    List<Reservation> findOpenByReferenceId(String referenceId);
    List<Reservation> findByItemAndLocation(InventoryItemId itemId, StockLocationId locationId);
    List<Reservation> findExpiredOpenReservations(Instant now);
    List<Reservation> findAllByStatus(ReservationStatus status);
    List<Reservation> findAllOpen();
}


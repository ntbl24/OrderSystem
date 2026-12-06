package com.abug.inventory.infrastructure.web.dto;

import com.abug.inventory.domain.model.Reservation;
import com.abug.inventory.domain.valueobject.ReservationStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ReservationDtos {
    private ReservationDtos() {}

    public record CreateReservationRequest(
            String referenceId,
            UUID locationId,
            boolean allowBackorder,
            Instant expiresAt,
            String description,
            @NotEmpty(message = "lines must not be empty") @Valid List<ReservationLineRequest> lines
    ) {}

    public record ReservationLineRequest(
            @NotBlank(message = "targetId is required") String targetId,
            @Min(value = 1, message = "quantity must be positive") int quantity,
            String lineItemId
    ) {}

    public record FulfillRequest(
            @Min(value = 1, message = "quantity must be positive") int quantity,
            String referenceId,
            String note
    ) {}

    public record RestockRequest(
            @NotNull(message = "inventoryItemId is required") UUID inventoryItemId,
            @NotNull(message = "locationId is required") UUID locationId,
            @Min(value = 1, message = "quantity must be positive") int quantity,
            boolean sellable,
            String referenceId,
            String note
    ) {}

    public record UpdateManualReservationRequest(
            @Min(value = 1, message = "newQuantity must be positive") int newQuantity,
            String description,
            String note
    ) {}

    public record ReleaseRequest(String note) {}

    public record ReservationResponse(
            UUID id,
            UUID inventoryItemId,
            UUID locationId,
            int quantity,
            int fulfilledQuantity,
            int remainingQuantity,
            String lineItemId,
            String referenceId,
            String description,
            boolean allowBackorder,
            ReservationStatus status,
            String createdBy,
            Instant expiresAt,
            Instant createdAt,
            Instant updatedAt
    ) {
        public static ReservationResponse from(Reservation r) {
            return new ReservationResponse(
                    r.id().value(),
                    r.inventoryItemId().value(),
                    r.locationId().value(),
                    r.quantity(),
                    r.fulfilledQuantity(),
                    r.remainingQuantity(),
                    r.lineItemId(),
                    r.referenceId(),
                    r.description(),
                    r.allowBackorder(),
                    r.status(),
                    r.createdBy(),
                    r.expiresAt(),
                    r.createdAt(),
                    r.updatedAt()
            );
        }
    }
}


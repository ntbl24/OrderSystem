package com.abug.inventory.domain.model;

import com.abug.inventory.domain.exception.BusinessRuleViolationException;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.ReservationId;
import com.abug.inventory.domain.valueobject.ReservationStatus;
import com.abug.inventory.domain.valueobject.StockLocationId;
import java.time.Instant;
import java.util.Objects;

public class Reservation {
    private final ReservationId id;
    private final InventoryItemId inventoryItemId;
    private final StockLocationId locationId;
    private int quantity;
    private int fulfilledQuantity;
    private final String lineItemId;
    private final String referenceId;
    private String description;
    private final boolean allowBackorder;
    private ReservationStatus status;
    private final String createdBy;
    private final Instant expiresAt;
    private Long version;
    private final Instant createdAt;
    private Instant updatedAt;

    private Reservation(
            ReservationId id,
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
            int quantity,
            int fulfilledQuantity,
            String lineItemId,
            String referenceId,
            String description,
            boolean allowBackorder,
            ReservationStatus status,
            String createdBy,
            Instant expiresAt,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        this.id = Objects.requireNonNull(id, "id must not be null");
        this.inventoryItemId = Objects.requireNonNull(inventoryItemId, "inventoryItemId must not be null");
        this.locationId = Objects.requireNonNull(locationId, "locationId must not be null");
        if (quantity <= 0) {
            throw new BusinessRuleViolationException("Reservation quantity must be positive");
        }
        if (fulfilledQuantity < 0 || fulfilledQuantity > quantity) {
            throw new BusinessRuleViolationException("Invalid fulfilledQuantity: " + fulfilledQuantity);
        }
        this.quantity = quantity;
        this.fulfilledQuantity = fulfilledQuantity;
        this.lineItemId = lineItemId;
        this.referenceId = referenceId;
        this.description = description;
        this.allowBackorder = allowBackorder;
        this.status = Objects.requireNonNull(status, "status must not be null");
        this.createdBy = createdBy;
        this.expiresAt = expiresAt;
        this.version = version;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static Reservation create(
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
            int quantity,
            String lineItemId,
            String referenceId,
            String description,
            boolean allowBackorder,
            String createdBy,
            Instant expiresAt,
            Instant now
    ) {
        Objects.requireNonNull(now, "now must not be null");
        return new Reservation(
                ReservationId.generate(),
                inventoryItemId,
                locationId,
                quantity,
                0,
                lineItemId,
                referenceId,
                description,
                allowBackorder,
                ReservationStatus.ACTIVE,
                createdBy,
                expiresAt,
                null,
                now,
                now
        );
    }

    public static Reservation reconstitute(
            ReservationId id,
            InventoryItemId inventoryItemId,
            StockLocationId locationId,
            int quantity,
            int fulfilledQuantity,
            String lineItemId,
            String referenceId,
            String description,
            boolean allowBackorder,
            ReservationStatus status,
            String createdBy,
            Instant expiresAt,
            Long version,
            Instant createdAt,
            Instant updatedAt
    ) {
        return new Reservation(
                id,
                inventoryItemId,
                locationId,
                quantity,
                fulfilledQuantity,
                lineItemId,
                referenceId,
                description,
                allowBackorder,
                status,
                createdBy,
                expiresAt,
                version,
                createdAt,
                updatedAt
        );
    }

    public int remainingQuantity() {
        return quantity - fulfilledQuantity;
    }

    public void fulfill(int qty, Instant now) {
        if (!status.isOpen()) {
            throw new BusinessRuleViolationException("Cannot fulfill reservation in status " + status);
        }
        if (qty <= 0 || qty > remainingQuantity()) {
            throw new BusinessRuleViolationException("Fulfill quantity " + qty + " exceeds remaining " + remainingQuantity());
        }
        this.fulfilledQuantity += qty;
        this.status = remainingQuantity() == 0 ? ReservationStatus.CONSUMED : ReservationStatus.PARTIALLY_FULFILLED;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    public int release(Instant now) {
        if (!status.isOpen()) {
            throw new BusinessRuleViolationException("Cannot release reservation in status " + status);
        }
        int released = remainingQuantity();
        this.status = ReservationStatus.RELEASED;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
        return released;
    }

    public int expire(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        if (!status.isOpen()) {
            throw new BusinessRuleViolationException("Cannot expire reservation in status " + status);
        }
        if (expiresAt == null || expiresAt.isAfter(now)) {
            throw new BusinessRuleViolationException("Reservation has not expired yet");
        }
        int released = remainingQuantity();
        this.status = ReservationStatus.EXPIRED;
        this.updatedAt = now;
        return released;
    }

    public int updateManualQuantity(int newQuantity, String newDescription, Instant now) {
        if (!status.isOpen()) {
            throw new BusinessRuleViolationException("Cannot edit reservation in status " + status);
        }
        if (newQuantity <= 0 || newQuantity < fulfilledQuantity) {
            throw new BusinessRuleViolationException("New quantity must be positive and >= fulfilledQuantity");
        }
        int delta = newQuantity - this.quantity;
        this.quantity = newQuantity;
        if (newDescription != null) {
            this.description = newDescription;
        }
        if (remainingQuantity() == 0) {
            this.status = ReservationStatus.CONSUMED;
        }
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
        return delta;
    }

    public ReservationId id() { return id; }
    public InventoryItemId inventoryItemId() { return inventoryItemId; }
    public StockLocationId locationId() { return locationId; }
    public int quantity() { return quantity; }
    public int fulfilledQuantity() { return fulfilledQuantity; }
    public String lineItemId() { return lineItemId; }
    public String referenceId() { return referenceId; }
    public String description() { return description; }
    public boolean allowBackorder() { return allowBackorder; }
    public ReservationStatus status() { return status; }
    public String createdBy() { return createdBy; }
    public Instant expiresAt() { return expiresAt; }
    public Long version() { return version; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
}


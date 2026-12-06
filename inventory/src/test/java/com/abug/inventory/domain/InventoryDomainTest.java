package com.abug.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.abug.inventory.domain.exception.BusinessRuleViolationException;
import com.abug.inventory.domain.exception.InsufficientStockException;
import com.abug.inventory.domain.model.InventoryLevel;
import com.abug.inventory.domain.model.Reservation;
import com.abug.inventory.domain.model.StockLocation;
import com.abug.inventory.domain.valueobject.Address;
import com.abug.inventory.domain.valueobject.InventoryItemId;
import com.abug.inventory.domain.valueobject.ReservationStatus;
import com.abug.inventory.domain.valueobject.StockLocationId;
import java.time.Instant;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class InventoryDomainTest {
    private static final Instant NOW = Instant.parse("2026-12-05T10:00:00Z");

    @Nested
    class StockLocationRules {
        @Test
        void deactivate_whenDefaultLocation_shouldThrowBusinessRuleViolation() {
            // Given
            StockLocation defaultLocation = StockLocation.create("Hanoi Warehouse", Address.empty(), true, NOW);

            // When / Then
            assertThatThrownBy(() -> defaultLocation.deactivate(NOW))
                    .isInstanceOf(BusinessRuleViolationException.class);
        }

        @Test
        void markAsDefault_whenInactive_shouldThrowBusinessRuleViolation() {
            // Given
            StockLocation location = StockLocation.create("HCM Warehouse", Address.empty(), false, NOW);
            location.deactivate(NOW);

            // When / Then
            assertThatThrownBy(() -> location.markAsDefault(NOW))
                    .isInstanceOf(BusinessRuleViolationException.class);
        }
    }

    @Nested
    class InventoryLevelRules {
        @Test
        void availableQuantity_shouldExcludeIncomingQuantity() {
            // Given
            InventoryLevel level = InventoryLevel.create(
                    InventoryItemId.generate(), StockLocationId.generate(), 100, 50, 10, NOW);
            level.reserve(20, false, NOW);

            // When / Then
            assertThat(level.availableQuantity()).isEqualTo(80);
            assertThat(level.incomingQuantity()).isEqualTo(50);
        }

        @Test
        void reserve_whenInsufficientAndNoBackorder_shouldThrowInsufficientStock() {
            // Given
            InventoryLevel level = InventoryLevel.create(
                    InventoryItemId.generate(), StockLocationId.generate(), 5, 0, 0, NOW);

            // When / Then
            assertThatThrownBy(() -> level.reserve(6, false, NOW))
                    .isInstanceOf(InsufficientStockException.class);
        }

        @Test
        void reserve_whenInsufficientAndAllowBackorder_shouldSucceed() {
            // Given
            InventoryLevel level = InventoryLevel.create(
                    InventoryItemId.generate(), StockLocationId.generate(), 5, 0, 0, NOW);

            // When
            level.reserve(8, true, NOW);

            // Then
            assertThat(level.reservedQuantity()).isEqualTo(8);
            assertThat(level.availableQuantity()).isEqualTo(-3);
        }

        @Test
        void adjustStocked_whenReducedBelowReserved_shouldThrowBusinessRuleViolation() {
            // Given
            InventoryLevel level = InventoryLevel.create(
                    InventoryItemId.generate(), StockLocationId.generate(), 10, 0, 0, NOW);
            level.reserve(6, false, NOW);

            // When / Then
            assertThatThrownBy(() -> level.adjustStocked(-5, NOW))
                    .isInstanceOf(BusinessRuleViolationException.class);
        }
    }

    @Nested
    class ReservationLifecycle {
        @Test
        void fulfill_partialThenRemaining_shouldTransitionToPartiallyFulfilledThenConsumed() {
            // Given
            Reservation reservation = Reservation.create(
                    InventoryItemId.generate(), StockLocationId.generate(),
                    10, "line-1", "order-1", "checkout", false, "user-1",
                    NOW.plusSeconds(600), NOW);

            // When
            reservation.fulfill(4, NOW);

            // Then
            assertThat(reservation.status()).isEqualTo(ReservationStatus.PARTIALLY_FULFILLED);
            assertThat(reservation.remainingQuantity()).isEqualTo(6);

            // When
            reservation.fulfill(6, NOW);

            // Then
            assertThat(reservation.status()).isEqualTo(ReservationStatus.CONSUMED);
            assertThat(reservation.remainingQuantity()).isZero();
        }

        @Test
        void expire_whenPastExpiry_shouldTransitionToExpiredAndReturnRemaining() {
            // Given
            Reservation reservation = Reservation.create(
                    InventoryItemId.generate(), StockLocationId.generate(),
                    5, "line-1", "order-1", "checkout", false, "user-1",
                    NOW.minusSeconds(10), NOW.minusSeconds(60));

            // When
            int released = reservation.expire(NOW);

            // Then
            assertThat(released).isEqualTo(5);
            assertThat(reservation.status()).isEqualTo(ReservationStatus.EXPIRED);
        }
    }
}


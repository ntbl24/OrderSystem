package com.abug.inventory;

import com.abug.inventory.application.port.in.*;
import com.abug.inventory.application.port.out.ClockPort;
import com.abug.inventory.domain.model.*;
import com.abug.inventory.domain.valueobject.*;
import com.abug.inventory.infrastructure.messaging.*;
import com.abug.inventory.infrastructure.persistence.jpa.InventoryOutboxJpaRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.ObjectMapper;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest
class InventoryCheckoutParticipantTest {
    @Autowired InventoryCheckoutParticipant participant;
    @Autowired StockLocationUseCase locations;
    @Autowired InventoryItemUseCase items;
    @Autowired InventoryLevelUseCase levels;
    @Autowired ReservationUseCase reservations;
    @Autowired InventoryOutboxJpaRepository outbox;
    @Autowired ObjectMapper mapper;
    @Autowired EntityManager em;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactionManager;
    @MockitoBean ClockPort clock;
    @org.springframework.test.context.bean.override.mockito.MockitoSpyBean
    com.abug.inventory.infrastructure.persistence.adapter.JpaOutboxAdapter outboxAdapter;
    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");
    private UUID saga, order, variant;
    private InventoryItem item;
    private StockLocation warehouse;
    private static int sequence;

    @BeforeEach void setUp() {
        when(clock.now()).thenReturn(NOW);
        int index = ++sequence;
        saga = UUID.nameUUIDFromBytes(("saga-" + index).getBytes());
        order = UUID.nameUUIDFromBytes(("order-" + index).getBytes());
        variant = UUID.nameUUIDFromBytes(("variant-" + index).getBytes());
        warehouse = locations.listLocations(false).stream().filter(StockLocation::isDefault).findFirst().orElseGet(() ->
                locations.createLocation(new StockLocationUseCase.CreateLocationCommand("Checkout warehouse", null, true)));
        item = items.createItem(new InventoryItemUseCase.CreateItemCommand("CHECKOUT-" + index, "Checkout item", true,
                UnitOfMeasure.EACH, VariantId.of(variant), 3));
        levels.activateLevel(new InventoryLevelUseCase.ActivateLevelCommand(item.id(), warehouse.id(), 30, 0, 2, "Initial"));
    }
    private String command(String type, String suffix, Object payload) {
        return mapper.writeValueAsString(new InventoryCheckoutWire.Envelope(UUID.randomUUID(), 1, type, "order", saga,
                order, saga + ":" + suffix, NOW, payload));
    }
    private Map<String, Object> reservePayload(int quantity) {
        return Map.of("referenceId", order, "expiresAt", NOW.plusSeconds(3600), "lines",
                List.of(Map.of("targetId", variant, "quantity", quantity, "lineItemId", "line-1")));
    }
    private void reserve() { participant.accept(command("ReserveInventory", "reserve", reservePayload(2))); }
    private List<String> replies() {
        return outbox.findAll().stream().filter(o -> saga.equals(o.getAggregateId()) && o.getTopic() != null)
                .map(o -> o.getEventType()).toList();
    }
    @Test void reservesResolvedMultiplierAndDeduplicatesNewEnvelopeAndSameMessage() {
        String raw = command("ReserveInventory", "reserve", reservePayload(2));
        participant.accept(raw); participant.accept(raw);
        participant.accept(command("ReserveInventory", "reserve", reservePayload(2)));
        assertThat(levels.getLevel(item.id(), warehouse.id()).reservedQuantity()).isEqualTo(6);
        assertThat(replies()).containsExactly("InventoryReserved");
        var reply = outbox.findAll().stream().filter(o -> saga.equals(o.getAggregateId())).findFirst().orElseThrow();
        assertThat(mapper.readTree(reply.getPayload()).path("payload").path("reservations").get(0).path("quantity").intValue()).isEqualTo(6);
    }
    @Test void releaseBeforeReserveLeavesPermanentTombstone() {
        participant.accept(command("ReleaseInventory", "release", Map.of("referenceId", order)));
        reserve();
        assertThat(levels.getLevel(item.id(), warehouse.id()).reservedQuantity()).isZero();
        assertThat(replies()).containsExactlyInAnyOrder("InventoryReleased", "InventoryReservationRejected");
    }
    @Test void changedOperationPayloadIsQuarantinableWithoutChangingStock() {
        reserve();
        assertThatThrownBy(() -> participant.accept(command("ReserveInventory", "reserve", reservePayload(3))))
                .isInstanceOf(InventoryCheckoutWire.InvalidCommand.class).hasMessage("OPERATION_CONFLICT");
        assertThat(levels.getLevel(item.id(), warehouse.id()).reservedQuantity()).isEqualTo(6);
    }
    @Test void rejectedAttemptRollsBackIdempotencyAndWritesRejectionInFreshTransaction() {
        participant.accept(command("ReserveInventory", "reserve", reservePayload(11)));
        assertThat(reservations.listByReferenceId(order.toString())).isEmpty();
        assertThat(levels.getLevel(item.id(), warehouse.id()).reservedQuantity()).isZero();
        assertThat(replies()).containsExactly("InventoryReservationRejected");
    }
    @Test void fulfillmentUsesExactReservationIdsAndQuantities() {
        reserve();
        var held = reservations.listByReferenceId(order.toString()).getFirst();
        String fulfill = command("FulfillInventory", "fulfill", Map.of("referenceId", order, "reservations",
                List.of(Map.of("id", held.id().value(), "quantity", 6))));
        participant.accept(fulfill); participant.accept(fulfill);
        assertThat(levels.getLevel(item.id(), warehouse.id()).stockedQuantity()).isEqualTo(24);
        assertThat(levels.getLevel(item.id(), warehouse.id()).reservedQuantity()).isZero();
        assertThat(replies()).containsExactlyInAnyOrder("InventoryReserved", "InventoryFulfilled");
    }
    @Test void wrongReservationCannotFallBackToStockCounters() {
        reserve();
        participant.accept(command("FulfillInventory", "fulfill", Map.of("referenceId", order, "reservations",
                List.of(Map.of("id", UUID.randomUUID(), "quantity", 6)))));
        assertThat(levels.getLevel(item.id(), warehouse.id()).stockedQuantity()).isEqualTo(30);
        assertThat(levels.getLevel(item.id(), warehouse.id()).reservedQuantity()).isEqualTo(6);
        assertThat(replies()).contains("InventoryFulfillmentRejected");
    }
    @Test void expiryIsCorrelatedAtomicAndOnlyEmittedOnce() {
        reserve();
        when(clock.now()).thenReturn(NOW.plusSeconds(3601));
        reservations.expireOverdueReservations(); reservations.expireOverdueReservations();
        assertThat(replies()).containsExactlyInAnyOrder("InventoryReserved", "InventoryReservationExpired");
        assertThat(levels.getLevel(item.id(), warehouse.id()).reservedQuantity()).isZero();
        participant.accept(command("ReserveInventory", "reserve-again", reservePayload(2)));
        assertThat(replies()).contains("InventoryReservationRejected");
    }
    @Test void transientReplyFailureRollsBackStockAndInboxSoRetryCanComplete() {
        String raw = command("ReserveInventory", "reserve", reservePayload(2));
        doThrow(new org.springframework.dao.TransientDataAccessResourceException("database unavailable"))
                .when(outboxAdapter).publishCheckout(eq("InventoryReserved"), eq(saga), eq(order), anyString(), any());
        assertThatThrownBy(() -> participant.accept(raw))
                .isInstanceOf(org.springframework.dao.TransientDataAccessResourceException.class);
        assertThat(levels.getLevel(item.id(), warehouse.id()).reservedQuantity()).isZero();
        assertThat(reservations.listByReferenceId(order.toString())).isEmpty();
        doCallRealMethod().when(outboxAdapter).publishCheckout(eq("InventoryReserved"), eq(saga), eq(order), anyString(), any());
        participant.accept(raw);
        assertThat(levels.getLevel(item.id(), warehouse.id()).reservedQuantity()).isEqualTo(6);
        assertThat(replies()).containsExactly("InventoryReserved");
    }
    @Test void duplicateDeliveryWithNewMessageStillBindsThatMessageIdentity() {
        reserve();
        String duplicate = command("ReserveInventory", "reserve", reservePayload(2));
        participant.accept(duplicate);
        String reused = duplicate.replace("\"ReserveInventory\"", "\"ReleaseInventory\"")
                .replace(saga + ":reserve", saga + ":release");
        assertThatThrownBy(() -> participant.accept(reused)).isInstanceOf(InventoryCheckoutWire.InvalidCommand.class)
                .hasMessage("MESSAGE_CONFLICT");
        assertThat(levels.getLevel(item.id(), warehouse.id()).reservedQuantity()).isEqualTo(6);
    }
    @Test void noFulfillmentAfterDeadlineEvenBeforeExpiryWorkerRuns() {
        reserve();
        var held = reservations.listByReferenceId(order.toString()).getFirst();
        when(clock.now()).thenReturn(NOW.plusSeconds(3600));
        participant.accept(command("FulfillInventory", "fulfill", Map.of("referenceId", order, "reservations",
                List.of(Map.of("id", held.id().value(), "quantity", 6)))));
        assertThat(levels.getLevel(item.id(), warehouse.id()).stockedQuantity()).isEqualTo(30);
        assertThat(replies()).contains("InventoryFulfillmentRejected");
    }
}

package com.abug.inventory.infrastructure.messaging;

import com.abug.inventory.application.port.in.ReservationUseCase;
import com.abug.inventory.application.port.in.ReservationUseCase.*;
import com.abug.inventory.application.port.out.ClockPort;
import com.abug.inventory.application.port.out.VariantInventoryItemRepository;
import com.abug.inventory.domain.exception.*;
import com.abug.inventory.domain.model.Reservation;
import com.abug.inventory.domain.valueobject.ReservationId;
import com.abug.inventory.domain.valueobject.VariantId;
import com.abug.inventory.infrastructure.persistence.adapter.JpaOutboxAdapter;
import com.abug.inventory.infrastructure.persistence.entity.*;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import static com.abug.inventory.infrastructure.messaging.InventoryCheckoutWire.*;

@Component
public class InventoryCheckoutParticipant {
    private final EntityManager em;
    private final ReservationUseCase reservations;
    private final VariantInventoryItemRepository variantLinks;
    private final JpaOutboxAdapter outbox;
    private final ObjectMapper mapper;
    private final ClockPort clock;
    private final TransactionTemplate tx;

    public InventoryCheckoutParticipant(EntityManager em, ReservationUseCase reservations,
            VariantInventoryItemRepository variantLinks, JpaOutboxAdapter outbox, ObjectMapper mapper,
            ClockPort clock, PlatformTransactionManager manager) {
        this.em = em; this.reservations = reservations; this.variantLinks = variantLinks;
        this.outbox = outbox; this.mapper = mapper; this.clock = clock;
        this.tx = new TransactionTemplate(manager);
        this.tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public void accept(String raw) {
        Command c = parse(raw, mapper);
        // First insertion is deliberately independent: concurrent creators recover outside the failed transaction.
        try {
            tx.executeWithoutResult(status -> {
                if (em.find(InventoryCheckoutEntity.class, c.orderId()) == null) {
                    em.persist(new InventoryCheckoutEntity(c.orderId(), c.sagaId()));
                    em.flush();
                }
            });
        } catch (DataIntegrityViolationException racedCreator) {
            // The winner is loaded and locked by the next transaction.
        }
        try {
            tx.executeWithoutResult(status -> attempt(c));
        } catch (InventoryDomainException | ArithmeticException rejection) {
            if (c.type().equals("ReleaseInventory")) throw rejection; // Invariant failure, not a successful release.
            // ReservationService's transaction has now fully rolled back, including all partial reservations.
            tx.executeWithoutResult(status -> recordRejection(c, rejectionCode(rejection)));
        }
    }

    private InventoryCheckoutEntity lock(Command c) {
        InventoryCheckoutEntity state = em.find(InventoryCheckoutEntity.class, c.orderId(), LockModeType.PESSIMISTIC_WRITE);
        require(state != null && state.getSagaId().equals(c.sagaId()), "REFERENCE_OWNER_CONFLICT");
        return state;
    }

    private boolean duplicate(Command c) {
        String hash = fingerprint(c, mapper);
        InventoryMessageEntity message = em.find(InventoryMessageEntity.class, c.messageId());
        if (message != null) {
            require(message.getFingerprint().equals(hash), "MESSAGE_CONFLICT");
            return true;
        }
        em.persist(new InventoryMessageEntity(c.messageId(), hash));
        List<InventoryInboxEntity> operations = em.createQuery(
                "select i from InventoryInboxEntity i where i.operationId = :id", InventoryInboxEntity.class)
                .setParameter("id", c.operationId()).getResultList();
        if (!operations.isEmpty()) {
            require(operations.getFirst().getFingerprint().equals(hash), "OPERATION_CONFLICT");
            return true;
        }
        return false;
    }

    private void attempt(Command c) {
        InventoryCheckoutEntity state = lock(c);
        if (duplicate(c)) return;
        Object reply = Map.of("referenceId", c.orderId());
        String type;
        switch (c.type()) {
            case "ReserveInventory" -> {
                if (!state.getState().equals(InventoryCheckoutEntity.STATE_NEW)) {
                    throw new BusinessRuleViolationException("REFERENCE_TERMINAL");
                }
                Instant deadline = Instant.parse(text(c.payload(), "expiresAt"));
                if (!deadline.isAfter(clock.now())) throw new BusinessRuleViolationException("DEADLINE_EXPIRED");
                List<ReserveLine> lines = new ArrayList<>();
                for (var line : c.payload().path("lines")) {
                    UUID variant = uuid(line, "targetId");
                    // The saga contract accepts variant IDs only. Do not use the legacy item-ID fallback.
                    if (variantLinks.findByVariantId(VariantId.of(variant)).isEmpty())
                        throw new ResourceNotFoundException("VARIANT_NOT_LINKED");
                    lines.add(new ReserveLine(variant.toString(), quantity(line), text(line, "lineItemId")));
                }
                List<Reservation> held = reservations.reserve(new ReserveStockCommand(
                        c.orderId().toString(), null, false, deadline, "Checkout saga " + c.sagaId(), lines));
                if (held.isEmpty() || held.stream().anyMatch(r -> !r.status().isOpen()
                        || !deadline.equals(r.expiresAt()) || !c.orderId().toString().equals(r.referenceId())))
                    throw new BusinessRuleViolationException("REFERENCE_TERMINAL");
                reply = Map.of("referenceId", c.orderId(), "reservations", held.stream()
                        .map(r -> Map.of("id", r.id().value(), "quantity", r.remainingQuantity())).toList());
                state.reserved(deadline, c.operationId());
                type = "InventoryReserved";
            }
            case "ReleaseInventory" -> {
                if (state.getState().equals(InventoryCheckoutEntity.STATE_FULFILLED)) {
                    throw new InvalidCommand("ALREADY_FULFILLED");
                }
                reservations.releaseByReference(new ReleaseByReferenceCommand(c.orderId().toString(), "Checkout compensation"));
                state.transition(InventoryCheckoutEntity.STATE_RELEASED); // Also persists an empty-release tombstone.
                type = "InventoryReleased";
            }
            case "FulfillInventory" -> {
                if (!state.getState().equals(InventoryCheckoutEntity.STATE_HELD) || !state.getExpiresAt().isAfter(clock.now())) {
                    throw new BusinessRuleViolationException("HOLD_NOT_ACTIVE");
                }
                Map<UUID, Integer> expected = new HashMap<>();
                for (Reservation r : reservations.listByReferenceId(c.orderId().toString())) {
                    if (!r.status().isOpen() || r.expiresAt() == null || !r.expiresAt().isAfter(clock.now()))
                        throw new BusinessRuleViolationException("HOLD_NOT_ACTIVE");
                    expected.put(r.id().value(), r.remainingQuantity());
                }
                Map<UUID, Integer> requested = new HashMap<>();
                c.payload().path("reservations").forEach(line -> requested.put(uuid(line, "id"), quantity(line)));
                if (expected.isEmpty() || !expected.equals(requested))
                    throw new BusinessRuleViolationException("RESERVATIONS_MISMATCH");
                // All IDs and quantities are checked before any mutation; never call legacy settle().
                requested.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entry ->
                        reservations.fulfill(new FulfillReservationCommand(new ReservationId(entry.getKey()),
                                entry.getValue(), c.orderId().toString(), "Checkout fulfillment")));
                state.transition(InventoryCheckoutEntity.STATE_FULFILLED);
                type = "InventoryFulfilled";
            }
            default -> throw new InvalidCommand("TYPE");
        }
        // Inventory's bulk atomic updates clear the persistence context. Reattach the workflow checkpoint.
        em.merge(state);
        finish(c, type, reply);
    }

    private void recordRejection(Command c, String code) {
        InventoryCheckoutEntity state = lock(c);
        if (duplicate(c)) return;
        if (c.type().equals("ReserveInventory") && state.getState().equals(InventoryCheckoutEntity.STATE_NEW)) {
            state.transition(InventoryCheckoutEntity.STATE_REJECTED);
        }
        finish(c, c.type().equals("ReserveInventory") ? "InventoryReservationRejected" : "InventoryFulfillmentRejected",
                Map.of("code", code));
    }
    private void finish(Command c, String type, Object payload) {
        em.persist(new InventoryInboxEntity(c.messageId(), c.operationId(), fingerprint(c, mapper), clock.now()));
        outbox.publishCheckout(type, c.sagaId(), c.orderId(), c.operationId(), payload);
    }
    private String rejectionCode(RuntimeException failure) {
        if (failure instanceof InsufficientStockException) return "INSUFFICIENT_STOCK";
        if (failure instanceof ResourceNotFoundException) return "INVENTORY_NOT_FOUND";
        if (failure instanceof ArithmeticException) return "QUANTITY_OVERFLOW";
        return "INVENTORY_RULE_VIOLATION";
    }
    public void quarantine(String source, String raw, String reason) {
        tx.executeWithoutResult(status -> {
            UUID id = UUID.nameUUIDFromBytes(source.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if (em.find(InventoryQuarantineEntity.class, id) == null) {
                var quarantine = new InventoryQuarantineEntity(id, source, hash(raw == null ? "" : raw), reason, clock.now());
                try {
                    Command command = parse(raw, mapper);
                    quarantine.identify(command.messageId(), command.sagaId(), command.orderId(), command.operationId());
                } catch (InvalidCommand malformed) {
                    // Source topic/partition/offset plus payload hash still identify malformed bytes safely.
                }
                em.persist(quarantine);
            }
        });
    }
}

package com.abug.order.infrastructure.persistence;

import com.abug.order.application.usecase.CheckoutOrchestrator;
import com.abug.order.infrastructure.persistence.entity.CheckoutInboxEntity;
import com.abug.order.infrastructure.persistence.jpa.CheckoutInboxJpaRepository;
import com.abug.order.infrastructure.persistence.jpa.CheckoutSagaJpaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CheckoutInboxProcessor {
    private static final int MAX_MESSAGE_SIZE = 262144;
    private static final Map<String, Set<String>> TYPES = Map.of(
            "inventory", Set.of(
                    "InventoryReserved", "InventoryReservationRejected", "InventoryReleased",
                    "InventoryFulfilled", "InventoryFulfillmentRejected", "InventoryReservationExpired"
            ),
            "payment", Set.of(
                    "PaymentInitiated", "PaymentInitiationRejected", "PaymentCaptured",
                    "PaymentFailed", "PaymentStatusObserved", "PaymentCancellationObserved"
            ),
            "cart", Set.of("CartCompleted", "CartUnlocked", "CartCommandRejected")
    );

    private final CheckoutInboxJpaRepository inbox;
    private final CheckoutSagaJpaRepository sagas;
    private final CheckoutOrchestrator orchestrator;
    private final ObjectMapper json;
    private final Clock clock;

    @Transactional
    public void accept(String raw, String trustedParticipant) {
        if (raw == null || raw.length() > MAX_MESSAGE_SIZE) {
            throw new IllegalArgumentException("Invalid message size");
        }
        var e = json.readTree(raw);
        String type = e.path("type").asString();
        if (e.path("schemaVersion").asInt() != 1
                || !trustedParticipant.equals(e.path("producer").asString())
                || !TYPES.getOrDefault(trustedParticipant, Set.of()).contains(type)
                || !e.path("payload").isObject()) {
            throw new IllegalArgumentException("Invalid checkout event contract");
        }
        UUID id = UUID.fromString(e.path("messageId").asString());
        UUID sagaId = UUID.fromString(e.path("sagaId").asString());
        String operation = e.path("operationId").asString();
        if (operation.isBlank() || operation.length() > 200) {
            throw new IllegalArgumentException("Invalid operation ID");
        }
        UUID order = e.hasNonNull("orderId") ? UUID.fromString(e.path("orderId").asString()) : null;

        // Serialize per saga before Inbox lookup, including concurrent duplicate deliveries.
        sagas.lockById(sagaId).orElseThrow(() -> new IllegalArgumentException("Unknown checkout"));
        String hash = hash(raw);
        var previous = inbox.findById(id);
        if (previous.isPresent()) {
            if (!previous.get().getPayloadHash().equals(hash)) {
                throw new IllegalArgumentException("Conflicting message ID");
            }
            return;
        }
        orchestrator.receive(sagaId, order, type, operation, e.get("payload"));
        var entry = new CheckoutInboxEntity(id, hash, clock.instant());
        inbox.save(entry);
    }

    private String hash(String raw) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8))
            );
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}

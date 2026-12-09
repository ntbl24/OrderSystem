package com.abug.cart.infrastructure.messaging;

import com.abug.cart.application.port.out.CartRepository;
import com.abug.cart.common.exception.AppException;
import com.abug.cart.domain.valueobject.CartId;
import com.abug.cart.domain.valueobject.OrderId;
import com.abug.cart.infrastructure.persistence.CheckoutMessageEntity;
import com.abug.cart.infrastructure.persistence.CheckoutMessageStore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.checkout.enabled", havingValue = "true")
public class CartCheckoutHandler {
    private static final int MAX_PAYLOAD_LENGTH = 32768;

    private final CartRepository carts;
    private final CheckoutMessageStore messages;
    private final JsonMapper mapper = JsonMapper.builder().build();

    public record CommandPayload(UUID cartId, UUID buyerId) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Envelope(
            UUID messageId,
            int schemaVersion,
            String type,
            String producer,
            UUID sagaId,
            UUID orderId,
            String operationId,
            Instant occurredAt,
            JsonNode payload
    ) {}

    public record Reply(
            UUID messageId,
            int schemaVersion,
            String type,
            String producer,
            UUID sagaId,
            UUID orderId,
            String operationId,
            Instant occurredAt,
            Map<String, Object> payload
    ) {}

    @Transactional
    public void handle(String key, String json, String sourceIdentity) {
        Envelope command;
        CommandPayload payload;
        try {
            if (json == null || json.length() > MAX_PAYLOAD_LENGTH) {
                throw new IllegalArgumentException("Payload missing or oversized");
            }
            command = mapper.readValue(json, Envelope.class);
            if (!isValidEnvelope(command, key)) {
                throw new IllegalArgumentException("Invalid envelope");
            }
            payload = mapper.treeToValue(command.payload(), CommandPayload.class);
            if (payload.cartId() == null || payload.buyerId() == null) {
                throw new IllegalArgumentException("Missing cartId or buyerId");
            }
        } catch (RuntimeException invalid) {
            quarantine(sourceIdentity, "INVALID_ENVELOPE");
            return;
        }

        String fingerprint = hash(
                command.sagaId() + "|" + command.operationId() + "|" + command.type() + "|"
                        + command.orderId() + "|" + payload.cartId() + "|" + payload.buyerId()
        );
        if (isDuplicateMessageOrOperation(command, fingerprint, sourceIdentity)) {
            return;
        }

        // Serialize different message IDs for the same cart before re-checking operation identity.
        var cart = carts.lockById(new CartId(payload.cartId())).orElse(null);
        var racedOperation = messages.byOperation(command.sagaId(), command.operationId());
        if (racedOperation != null) {
            if (!Objects.equals(racedOperation.getFingerprint(), fingerprint)) {
                quarantine(sourceIdentity, "OPERATION_CONFLICT");
            }
            return;
        }

        String outcomeType;
        Map<String, Object> response;
        try {
            if (cart == null) {
                throw new IllegalArgumentException("CART_NOT_FOUND");
            }
            if ("CompleteCart".equals(command.type())) {
                cart.completeCheckout(command.sagaId(), payload.buyerId(), OrderId.of(command.orderId()));
                outcomeType = "CartCompleted";
            } else {
                OrderId orderId = command.orderId() == null ? null : OrderId.of(command.orderId());
                cart.unlockFromCheckout(command.sagaId(), payload.buyerId(), orderId);
                outcomeType = "CartUnlocked";
            }
            // Persistence failures deliberately escape: inbox and effect must roll back together.
            response = Map.of("cartId", payload.cartId());
        } catch (AppException rejection) {
            outcomeType = "CartCommandRejected";
            response = Map.of("code", "WRONG_OWNER_OR_STATE");
        } catch (IllegalArgumentException rejection) {
            outcomeType = "CartCommandRejected";
            response = Map.of("code", "CART_NOT_FOUND");
        }

        if (!"CartCommandRejected".equals(outcomeType)) {
            carts.save(cart);
        }

        String reply = mapper.writeValueAsString(new Reply(
                UUID.randomUUID(),
                1,
                outcomeType,
                "cart",
                command.sagaId(),
                command.orderId(),
                command.operationId(),
                Instant.now(),
                response
        ));
        var row = new CheckoutMessageEntity(
                command.messageId(),
                command.sagaId(),
                command.operationId(),
                fingerprint,
                reply,
                outcomeType,
                Instant.now()
        );
        messages.add(row);
    }

    @Transactional
    public void quarantine(String source, String reason) {
        UUID id = UUID.nameUUIDFromBytes(source.getBytes(StandardCharsets.UTF_8));
        if (messages.byMessage(id) != null) {
            return;
        }
        var row = new CheckoutMessageEntity(id, reason, source, true, Instant.now());
        messages.add(row);
    }

    private boolean isValidEnvelope(Envelope command, String key) {
        if (command.schemaVersion() != 1
                || !"order".equals(command.producer())
                || command.messageId() == null
                || command.sagaId() == null
                || !command.sagaId().toString().equals(key)
                || command.operationId() == null
                || command.operationId().isBlank()
                || command.operationId().length() > 200
                || command.occurredAt() == null) {
            return false;
        }
        boolean supportedType = "CompleteCart".equals(command.type()) || "UnlockCart".equals(command.type());
        if (!supportedType) {
            return false;
        }
        return !"CompleteCart".equals(command.type()) || command.orderId() != null;
    }

    private boolean isDuplicateMessageOrOperation(Envelope command, String fingerprint, String sourceIdentity) {
        var previous = messages.byMessage(command.messageId());
        if (previous == null) {
            previous = messages.byOperation(command.sagaId(), command.operationId());
        }
        if (previous == null) {
            return false;
        }
        if (!Objects.equals(previous.getFingerprint(), fingerprint)) {
            quarantine(sourceIdentity, "OPERATION_CONFLICT");
        }
        return true;
    }

    private static String hash(String input) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8))
            );
        } catch (java.security.NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}

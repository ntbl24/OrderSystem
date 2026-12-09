package com.abug.inventory.infrastructure.messaging;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

public final class InventoryCheckoutWire {
    private InventoryCheckoutWire() {}
    public record Command(UUID messageId, int schemaVersion, String type, String producer,
                          UUID sagaId, UUID orderId, String operationId, Instant occurredAt, JsonNode payload) {}
    public record Envelope(UUID messageId, int schemaVersion, String type, String producer,
                           UUID sagaId, UUID orderId, String operationId, Instant occurredAt, Object payload) {}
    public static final class InvalidCommand extends RuntimeException {
        public InvalidCommand(String reason) { super(reason); }
    }
    public static Command parse(String raw, ObjectMapper mapper) {
        try {
            require(raw != null && raw.length() <= 65536, "PAYLOAD_SIZE");
            JsonNode n = mapper.readTree(raw);
            require(n.isObject() && n.path("schemaVersion").isIntegralNumber()
                    && n.path("schemaVersion").intValue() == 1, "SCHEMA");
            String type = text(n, "type");
            require(Set.of("ReserveInventory", "ReleaseInventory", "FulfillInventory").contains(type), "TYPE");
            require("order".equals(text(n, "producer")), "PRODUCER");
            UUID message = uuid(n, "messageId"), saga = uuid(n, "sagaId"), order = uuid(n, "orderId");
            String operation = text(n, "operationId");
            require(operation.length() <= 200, "OPERATION_ID");
            Instant occurredAt = Instant.parse(text(n, "occurredAt"));
            JsonNode p = n.path("payload");
            require(p.isObject() && order.equals(uuid(p, "referenceId")), "REFERENCE");
            if (type.equals("ReserveInventory")) {
                Instant.parse(text(p, "expiresAt"));
                lines(p.path("lines"));
                for (JsonNode line : p.path("lines")) {
                    uuid(line, "targetId");
                    require(text(line, "lineItemId").length() <= 128, "LINE_ITEM");
                    quantity(line);
                }
            } else if (type.equals("FulfillInventory")) {
                lines(p.path("reservations"));
                Set<UUID> ids = new HashSet<>();
                for (JsonNode line : p.path("reservations")) {
                    require(ids.add(uuid(line, "id")), "DUPLICATE_RESERVATION");
                    quantity(line);
                }
            }
            return new Command(message, 1, type, "order", saga, order, operation, occurredAt, p);
        } catch (InvalidCommand e) { throw e; }
        catch (RuntimeException e) { throw new InvalidCommand("MALFORMED"); }
    }
    private static void lines(JsonNode n) { require(n.isArray() && !n.isEmpty() && n.size() <= 500, "LINES"); }
    public static int quantity(JsonNode n) {
        JsonNode q = n.path("quantity");
        require(q.isIntegralNumber() && q.canConvertToInt() && q.intValue() > 0, "QUANTITY");
        return q.intValue();
    }
    public static UUID uuid(JsonNode n, String field) {
        String value = text(n, field);
        UUID id = UUID.fromString(value);
        require(id.toString().equalsIgnoreCase(value), "UUID");
        return id;
    }
    public static String text(JsonNode n, String field) {
        JsonNode v = n.path(field);
        require(v.isString() && !v.stringValue().isBlank(), "MISSING_" + field);
        return v.stringValue();
    }
    public static void require(boolean condition, String reason) { if (!condition) throw new InvalidCommand(reason); }
    public static String fingerprint(Command c, ObjectMapper mapper) {
        // Sorting object keys makes irrelevant JSON property order immaterial; array order remains meaningful.
        return hash(c.type() + "|" + c.sagaId() + "|" + c.orderId() + "|" + c.operationId()
                + "|" + mapper.writeValueAsString(canonical(c.payload())));
    }
    private static Object canonical(JsonNode n) {
        if (n.isObject()) {
            Map<String, Object> result = new TreeMap<>();
            n.properties().forEach(e -> result.put(e.getKey(), canonical(e.getValue())));
            return result;
        }
        if (n.isArray()) {
            List<Object> result = new ArrayList<>(); n.forEach(v -> result.add(canonical(v))); return result;
        }
        return n;
    }
    public static String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}

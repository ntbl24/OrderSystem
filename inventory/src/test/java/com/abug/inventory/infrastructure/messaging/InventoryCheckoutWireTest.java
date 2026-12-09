package com.abug.inventory.infrastructure.messaging;

import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.*;

class InventoryCheckoutWireTest {
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final UUID id = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private String reserve(Object quantity) {
        return mapper.writeValueAsString(new InventoryCheckoutWire.Envelope(id, 1, "ReserveInventory", "order", id, id,
                id + ":reserve", Instant.parse("2026-12-01T00:00:00Z"), Map.of("referenceId", id,
                "expiresAt", "2026-12-02T00:00:00Z", "lines", List.of(Map.of("targetId", id,
                        "lineItemId", "line-1", "quantity", quantity)))));
    }
    @Test void acceptsStringEnvelopeWithoutJavaTypeHeaders() {
        var command = InventoryCheckoutWire.parse(reserve(1), mapper);
        assertThat(command.operationId()).isEqualTo(id + ":reserve");
        assertThat(command.payload().path("lines").get(0).path("quantity").intValue()).isEqualTo(1);
    }
    @Test void rejectsFractionalNegativeZeroAndOverflowQuantities() {
        for (Object q : List.of(0, -1, 1.5, 2147483648L, "1"))
            assertThatThrownBy(() -> InventoryCheckoutWire.parse(reserve(q), mapper))
                    .isInstanceOf(InventoryCheckoutWire.InvalidCommand.class);
    }
    @Test void rejectsMalformedWrongProducerVersionAndOversizedPayloads() {
        for (String raw : List.of("not-json", "{}", reserve(1).replace("\"order\"", "\"payment\""),
                reserve(1).replace("\"schemaVersion\":1", "\"schemaVersion\":2"), "x".repeat(65537)))
            assertThatThrownBy(() -> InventoryCheckoutWire.parse(raw, mapper))
                    .isInstanceOf(InventoryCheckoutWire.InvalidCommand.class);
    }
    @Test void canonicalFingerprintIgnoresObjectPropertyOrderAndDeliveryIdentity() {
        var first = InventoryCheckoutWire.parse(reserve(2), mapper);
        var second = InventoryCheckoutWire.parse(reserve(2).replace("\"referenceId\":\"" + id + "\",", "")
                .replace("\"payload\":{", "\"payload\":{\"referenceId\":\"" + id + "\","), mapper);
        assertThat(InventoryCheckoutWire.fingerprint(first, mapper)).isEqualTo(InventoryCheckoutWire.fingerprint(second, mapper));
    }
}

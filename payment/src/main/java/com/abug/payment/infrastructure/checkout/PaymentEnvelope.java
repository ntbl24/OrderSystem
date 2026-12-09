package com.abug.payment.infrastructure.checkout;

import tools.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;

public record PaymentEnvelope(UUID messageId, int schemaVersion, String type, String producer,
                              UUID sagaId, UUID orderId, String operationId, Instant occurredAt, JsonNode payload) {
    public void validate() { validateEnvelope(); validatePayload(); }
    public void validateEnvelope() {
        if (messageId == null || schemaVersion != 1 || !"order".equals(producer) || sagaId == null || orderId == null
                || operationId == null || operationId.isBlank() || operationId.length() > 128 || occurredAt == null
                || !Set.of("CreatePayment", "RecheckPayment", "CancelPayment").contains(type)
                || payload == null || !payload.isObject()) throw new IllegalArgumentException("INVALID_ENVELOPE");
    }
    public void validatePayload() {
        if ("CreatePayment".equals(type)) {
            fields(Set.of("userId", "amount", "currencyCode", "provider", "clientIp", "expiresAt"));
            UUID.fromString(text("userId"));
            if (!payload.path("amount").isIntegralNumber() || !payload.path("amount").canConvertToLong()
                    || payload.path("amount").asLong() <= 0 || payload.path("amount").asLong() > Long.MAX_VALUE / 100
                    || !"VND".equals(text("currencyCode")) || !"vnpay".equals(text("provider")))
                throw new IllegalArgumentException("UNSUPPORTED_PAYMENT_INPUT");
            String ip = text("clientIp");
            if (ip.length() > 64 || !ip.matches("[0-9a-fA-F:.]+")) throw new IllegalArgumentException("INVALID_CLIENT_IP");
            Instant.parse(text("expiresAt"));
        } else {
            fields(Set.of("paymentId"));
            UUID.fromString(text("paymentId"));
        }
    }
    private void fields(Set<String> expected) {
        if (payload.size() != expected.size()) throw new IllegalArgumentException("INVALID_PAYLOAD_FIELDS");
        expected.forEach(this::textUnlessAmount);
    }
    private void textUnlessAmount(String field) { if (!"amount".equals(field)) text(field); }
    public String text(String field) {
        JsonNode n = payload.path(field);
        if (!n.isTextual() || n.asText().isBlank()) throw new IllegalArgumentException("INVALID_" + field);
        return n.asText();
    }
}

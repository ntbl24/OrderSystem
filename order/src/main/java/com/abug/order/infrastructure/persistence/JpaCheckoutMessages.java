package com.abug.order.infrastructure.persistence;

import com.abug.order.application.port.out.CheckoutMessages;
import com.abug.order.domain.model.CheckoutSaga;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class JpaCheckoutMessages implements CheckoutMessages {
    private final CheckoutOutboxJpaRepository repository;
    private final ObjectMapper json;
    private final Clock clock;

    @Value("${app.checkout.topics.inventory-commands:checkout.inventory.commands.v1}")
    String inventoryTopic;
    @Value("${app.checkout.topics.payment-commands:checkout.payment.commands.v1}")
    String paymentTopic;
    @Value("${app.checkout.topics.cart-commands:checkout.cart.commands.v1}")
    String cartTopic;

    private String topic(String participant) {
        return switch (participant) {
            case "inventory" -> inventoryTopic;
            case "payment" -> paymentTopic;
            case "cart" -> cartTopic;
            default -> throw new IllegalArgumentException("Unknown checkout participant");
        };
    }

    @Override
    @Transactional
    public void command(CheckoutSaga saga, String participant, String type, Object payload) {
        var existing = repository.findByOperationId(saga.getOperationId());
        if (existing.isPresent()) {
            // Redeliver the SAME envelope if the reply was lost; participants replay their stored result.
            var e = existing.get();
            e.publishedAt = null;
            e.availableAt = clock.instant();
            return;
        }
        var e = new CheckoutOutboxEntity();
        e.id = UUID.randomUUID();
        e.operationId = saga.getOperationId();
        e.sagaId = saga.getId();
        e.topic = topic(participant);

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("messageId", e.id);
        envelope.put("schemaVersion", 1);
        envelope.put("type", type);
        envelope.put("producer", "order");
        envelope.put("sagaId", saga.getId());
        envelope.put("orderId", saga.getOrderId());
        envelope.put("operationId", e.operationId);
        envelope.put("occurredAt", clock.instant());
        envelope.put("payload", payload);

        e.body = json.writeValueAsString(envelope);
        e.availableAt = clock.instant();
        repository.save(e);
    }
}

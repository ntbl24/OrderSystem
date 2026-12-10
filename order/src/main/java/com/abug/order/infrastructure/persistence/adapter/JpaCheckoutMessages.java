package com.abug.order.infrastructure.persistence.adapter;

import com.abug.order.application.port.out.CheckoutMessages;
import com.abug.order.domain.model.CheckoutSaga;
import com.abug.order.infrastructure.persistence.jpa.CheckoutOutboxJpaRepository;
import com.abug.order.infrastructure.persistence.entity.CheckoutOutboxEntity;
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
            CheckoutOutboxEntity e = existing.get();
            e.redeliver(clock.instant());
            return;
        }
        UUID outboxId = UUID.randomUUID();

        Map<String, Object> envelope = new LinkedHashMap<>();
        envelope.put("messageId", outboxId);
        envelope.put("schemaVersion", 1);
        envelope.put("type", type);
        envelope.put("producer", "order");
        envelope.put("sagaId", saga.getId());
        envelope.put("orderId", saga.getOrderId());
        envelope.put("operationId", saga.getOperationId());
        envelope.put("occurredAt", clock.instant());
        envelope.put("payload", payload);

        CheckoutOutboxEntity e = new CheckoutOutboxEntity(outboxId, saga.getOperationId(), topic(participant), saga.getId(), json.writeValueAsString(envelope), clock.instant());
        repository.save(e);
    }
}

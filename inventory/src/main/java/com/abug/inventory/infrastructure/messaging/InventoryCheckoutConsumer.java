package com.abug.inventory.infrastructure.messaging;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "app.checkout.enabled", havingValue = "true")
public class InventoryCheckoutConsumer {
    private final InventoryCheckoutParticipant participant;
    private final tools.jackson.databind.ObjectMapper mapper;
    public InventoryCheckoutConsumer(InventoryCheckoutParticipant participant, tools.jackson.databind.ObjectMapper mapper) {
        this.participant = participant; this.mapper = mapper;
    }
    @KafkaListener(topics = "${app.checkout.commands-topic:checkout.inventory.commands.v1}",
            groupId = "${app.checkout.group-id:inventory-checkout-v1}", containerFactory = "inventoryCheckoutListenerFactory")
    public void consume(ConsumerRecord<String, String> record) {
        var command = InventoryCheckoutWire.parse(record.value(), mapper);
        InventoryCheckoutWire.require(command.sagaId().toString().equals(record.key()), "KEY");
        participant.accept(record.value());
    }
}

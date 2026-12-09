package com.abug.fulfillment.infrastructure.messaging;

import com.abug.fulfillment.application.usecase.OrderFulfillmentIntakeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "fulfillment.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class OrderFulfillmentEventListener {

    private final OrderFulfillmentIntakeService intakeService;

    @KafkaListener(
            topics = "${fulfillment.kafka.topics.order-events:order.fulfillment.events.v1}",
            groupId = "${spring.kafka.consumer.group-id:fulfillment-service-v1}"
    )
    public void onOrderEvent(String rawMessage) {
        intakeService.acceptRawEvent(rawMessage);
    }
}


package com.abug.order.infrastructure.messaging;

import com.abug.order.infrastructure.persistence.CheckoutInboxProcessor;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.checkout.enabled", havingValue = "true")
public class CheckoutEventListener {
    private final CheckoutInboxProcessor inbox;

    @KafkaListener(
            topics = "${app.checkout.topics.inventory-events:checkout.inventory.events.v1}",
            groupId = "order-checkout-v1",
            containerFactory = "checkoutListenerFactory"
    )
    public void inventory(String body) {
        inbox.accept(body, "inventory");
    }

    @KafkaListener(
            topics = "${app.checkout.topics.payment-events:checkout.payment.events.v1}",
            groupId = "order-checkout-v1",
            containerFactory = "checkoutListenerFactory"
    )
    public void payment(String body) {
        inbox.accept(body, "payment");
    }

    @KafkaListener(
            topics = "${app.checkout.topics.cart-events:checkout.cart.events.v1}",
            groupId = "order-checkout-v1",
            containerFactory = "checkoutListenerFactory"
    )
    public void cart(String body) {
        inbox.accept(body, "cart");
    }
}

package com.abug.cart.infrastructure.messaging;

import com.abug.cart.infrastructure.persistence.CheckoutMessageStore;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "app.checkout.enabled", havingValue = "true")
public class CartCheckoutKafka {
    private final CartCheckoutHandler handler;
    private final CheckoutMessageStore store;
    private final KafkaTemplate<String, String> kafka;
    private final String repliesTopic;

    public CartCheckoutKafka(
            CartCheckoutHandler handler,
            CheckoutMessageStore store,
            KafkaTemplate<String, String> kafka,
            @Value("${app.checkout.replies-topic:checkout.cart.events.v1}") String repliesTopic
    ) {
        this.handler = handler;
        this.store = store;
        this.kafka = kafka;
        this.repliesTopic = repliesTopic;
    }

    @KafkaListener(
            topics = "${app.checkout.commands-topic:checkout.cart.commands.v1}",
            groupId = "${app.checkout.consumer-group:cart-checkout-v1}"
    )
    public void consume(ConsumerRecord<String, String> record) {
        handler.handle(record.key(), record.value(), identity(record));
    }

    @Scheduled(fixedDelayString = "${app.checkout.publish-delay-ms:1000}")
    public void publish() {
        // claim commits before network I/O; every completion is fenced against stale workers.
        for (var delivery : store.claim(Instant.now())) {
            boolean sent = false;
            try {
                kafka.send(repliesTopic, delivery.saga().toString(), delivery.json()).get(10, TimeUnit.SECONDS);
                sent = true;
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            } catch (Exception retryable) {
                // Retained in outbox; bounded exponential retry.
            }
            store.finish(delivery, sent, Instant.now());
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
        }
    }

    static String identity(ConsumerRecord<?, ?> record) {
        return record.topic() + ":" + record.partition() + ":" + record.offset();
    }
}

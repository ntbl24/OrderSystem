package com.abug.cart.infrastructure.configuration;

import com.abug.cart.infrastructure.messaging.CartCheckoutHandler;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.util.backoff.FixedBackOff;

@Configuration(proxyBeanMethods = false)
@EnableKafka
@EnableScheduling
@ConditionalOnProperty(name = "app.checkout.enabled", havingValue = "true")
public class CartCheckoutKafkaConfig {
    @Bean
    DefaultErrorHandler checkoutErrorHandler(CartCheckoutHandler handler) {
        // Exhaustion is durable quarantine, never a successful business outcome.
        return new DefaultErrorHandler(
                (record, error) -> handler.quarantine(
                        record.topic() + ":" + record.partition() + ":" + record.offset(),
                        "RETRY_EXHAUSTED"
                ),
                new FixedBackOff(1000, 4)
        );
    }
}

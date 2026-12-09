package com.abug.inventory.infrastructure.messaging;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
@EnableKafka
@org.springframework.scheduling.annotation.EnableScheduling
@ConditionalOnProperty(name = "app.checkout.enabled", havingValue = "true")
public class InventoryCheckoutKafkaConfig {
    @Bean
    ConcurrentKafkaListenerContainerFactory<String, String> inventoryCheckoutListenerFactory(
            ConsumerFactory<String, String> consumerFactory, InventoryCheckoutParticipant participant,
            @org.springframework.beans.factory.annotation.Value("${spring.kafka.listener.auto-startup:true}") boolean autoStartup) {
        var factory = new ConcurrentKafkaListenerContainerFactory<String, String>();
        factory.setConsumerFactory(consumerFactory);
        factory.setAutoStartup(autoStartup);
        var errors = new DefaultErrorHandler((ConsumerRecord<?, ?> record, Exception exception) -> {
            // Failure to retain quarantine throws: offset is not acknowledged on quarantine database failure.
            participant.quarantine(record.topic() + ":" + record.partition() + ":" + record.offset(),
                    (String) record.value(), "RETRIES_EXHAUSTED");
        }, new FixedBackOff(1000L, 4L));
        errors.addNotRetryableExceptions(InventoryCheckoutWire.InvalidCommand.class);
        factory.setCommonErrorHandler(errors);
        return factory;
    }
}

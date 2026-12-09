package com.abug.order.infrastructure.messaging;

import com.abug.order.infrastructure.persistence.CheckoutQuarantine;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.listener.ContainerProperties.AckMode;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;

@Configuration
@ConditionalOnProperty(name = "app.checkout.enabled", havingValue = "true")
public class CheckoutKafkaConfiguration {
    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, String> checkoutListenerFactory(
            ConsumerFactory<String, String> consumerFactory,
            CheckoutQuarantine quarantine
    ) {
        var factory = new ConcurrentKafkaListenerContainerFactory<String, String>();
        factory.setConsumerFactory(consumerFactory);
        var errors = new DefaultErrorHandler(
                (record, ex) -> quarantine.retain(
                        record.topic(),
                        record.partition(),
                        record.offset(),
                        String.valueOf(record.value()),
                        ex.getClass().getSimpleName()
                ),
                new FixedBackOff(2000, 4)
        );
        errors.addNotRetryableExceptions(IllegalArgumentException.class);
        factory.setCommonErrorHandler(errors);
        factory.getContainerProperties().setAckMode(AckMode.RECORD);
        return factory;
    }
}

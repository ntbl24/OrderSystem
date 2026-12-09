package com.abug.payment.infrastructure.checkout;

import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.common.serialization.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.*;
import org.springframework.core.env.Environment;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.util.backoff.FixedBackOff;
import java.util.*;

@Configuration(proxyBeanMethods = false)
@ConditionalOnProperty(name = "app.checkout.enabled", havingValue = "true")
@EnableScheduling
@EnableKafka
public class PaymentCheckoutConfiguration {
    private Map<String, Object> connection(Environment env) {
        Map<String, Object> p = new HashMap<>();
        p.put("bootstrap.servers", env.getProperty("spring.kafka.bootstrap-servers", "localhost:9092"));
        for (String key : List.of("security.protocol", "sasl.mechanism", "sasl.jaas.config", "ssl.truststore.location",
                "ssl.truststore.password", "ssl.keystore.location", "ssl.keystore.password", "ssl.key.password")) {
            String value = env.getProperty("spring.kafka.properties." + key);
            if (value != null) p.put(key, value);
        }
        return p;
    }
    @Bean
    KafkaTemplate<String, String> checkoutKafkaTemplate(Environment env) {
        Map<String, Object> p = connection(env);
        p.put(ProducerConfig.ACKS_CONFIG, "all");
        p.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        p.put(ProducerConfig.MAX_BLOCK_MS_CONFIG, 10000);
        p.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 30000);
        p.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 10000);
        return new KafkaTemplate<>(new DefaultKafkaProducerFactory<>(p, new StringSerializer(), new StringSerializer()));
    }
    @Bean
    ConcurrentKafkaListenerContainerFactory<String, String> checkoutKafkaListenerContainerFactory(Environment env, PaymentCheckoutStore store) {
        Map<String, Object> p = connection(env);
        p.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);
        p.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        p.put(ConsumerConfig.MAX_POLL_RECORDS_CONFIG, 10);
        var factory = new ConcurrentKafkaListenerContainerFactory<String, String>();
        factory.setConsumerFactory(new DefaultKafkaConsumerFactory<>(p, new StringDeserializer(), new StringDeserializer()));
        factory.setCommonErrorHandler(new DefaultErrorHandler((record, failure) ->
                store.quarantine("CONSUMER_RETRY_EXHAUSTED", String.valueOf(record.value())), new FixedBackOff(1000, 4)));
        return factory;
    }
}

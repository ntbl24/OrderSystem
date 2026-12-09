package com.abug.payment;

import com.abug.payment.infrastructure.checkout.PaymentEnvelope;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.*;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import tools.jackson.databind.json.JsonMapper;
import java.time.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(properties = {"app.checkout.enabled=true", "app.checkout.poll-ms=100", "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.datasource.url=jdbc:h2:mem:payment_kafka;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"})
@EmbeddedKafka(partitions = 1, topics = {"checkout.payment.commands.v1", "checkout.payment.events.v1"},
        bootstrapServersProperty = "spring.kafka.bootstrap-servers")
class PaymentCheckoutKafkaTest {
    @Autowired EmbeddedKafkaBroker broker;
    @Autowired KafkaTemplate<String, String> kafka;
    @Autowired JsonMapper json;
    @Test void realStringWireCommandAndDuplicateProduceSameDurableInitiation() throws Exception {
        var props = KafkaTestUtils.consumerProps("payment-contract-test", "false", broker);
        try (Consumer<String, String> consumer = new DefaultKafkaConsumerFactory<>(props, new StringDeserializer(), new StringDeserializer()).createConsumer()) {
            broker.consumeFromAnEmbeddedTopic(consumer, "checkout.payment.events.v1");
            UUID saga = UUID.randomUUID();
            Instant now = Instant.now();
            var command = new PaymentEnvelope(UUID.randomUUID(), 1, "CreatePayment", "order", saga, UUID.randomUUID(),
                    saga + ":payment", now, json.valueToTree(Map.of("userId", UUID.randomUUID(), "amount", 250000,
                    "provider", "vnpay", "currencyCode", "VND", "clientIp", "127.0.0.1", "expiresAt", now.plusSeconds(900))));
            String raw = json.writeValueAsString(command);
            kafka.send("checkout.payment.commands.v1", saga.toString(), raw).get(20, TimeUnit.SECONDS);
            PaymentEnvelope first = awaitEvent(consumer, saga);
            assertThat(first.type()).isEqualTo("PaymentInitiated");
            assertThat(first.operationId()).isEqualTo(command.operationId());
            assertThat(first.payload().path("checkoutUrl").asText()).contains("vnp_TxnRef=", "vnp_SecureHash=");
            kafka.send("checkout.payment.commands.v1", saga.toString(), raw).get(20, TimeUnit.SECONDS);
            PaymentEnvelope replay = awaitEvent(consumer, saga);
            assertThat(replay).isEqualTo(first);
        }
    }
    private PaymentEnvelope awaitEvent(Consumer<String, String> consumer, UUID saga) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(25);
        while (System.nanoTime() < deadline) {
            for (var record : consumer.poll(Duration.ofMillis(500))) {
                if (saga.toString().equals(record.key())) {
                    assertThat(record.headers().lastHeader("__TypeId__")).isNull();
                    return json.readValue(record.value(), PaymentEnvelope.class);
                }
            }
        }
        throw new AssertionError("No payment reply from embedded Kafka before deadline");
    }
}

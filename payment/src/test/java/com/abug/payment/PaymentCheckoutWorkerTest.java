package com.abug.payment;

import com.abug.payment.application.usecase.PaymentProviderRegistry;
import com.abug.payment.infrastructure.checkout.*;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentCheckoutWorkerTest {
    @Mock PaymentCheckoutStore store;
    @Mock PaymentProviderRegistry registry;
    @Mock KafkaTemplate<String, String> kafka;
    final JsonMapper json = JsonMapper.builder().findAndAddModules().build();
    PaymentCheckoutWorker worker;
    PaymentCheckoutStore.Claim claim;
    UUID saga = UUID.fromString("10000000-0000-0000-0000-000000000001");
    @BeforeEach void setup() {
        worker = new PaymentCheckoutWorker(store, registry, kafka, json, "checkout.payment.events.v1");
        var event = new PaymentEnvelope(UUID.randomUUID(), 1, "PaymentInitiated", "payment", saga, UUID.randomUUID(),
                saga + ":payment", Instant.parse("2026-12-08T09:00:00Z"), json.valueToTree(Map.of("checkoutUrl", "https://payment.example")));
        claim = new PaymentCheckoutStore.Claim("out:reply:payment", "lease", json.writeValueAsString(event), null);
    }
    @Test void marksSentOnlyAfterBrokerAcknowledgementUsingStringEnvelopeAndSagaKey() throws Exception {
        when(store.claim("OUTBOX")).thenReturn(List.of(claim));
        CompletableFuture<SendResult<String, String>> ack = mock(CompletableFuture.class);
        when(kafka.send("checkout.payment.events.v1", saga.toString(), claim.body())).thenReturn(ack);
        when(ack.get(20, TimeUnit.SECONDS)).thenAnswer(call -> {
            verify(store, never()).sent(any()); return null;
        });
        worker.publish();
        var order = inOrder(kafka, ack, store);
        order.verify(kafka).send("checkout.payment.events.v1", saga.toString(), claim.body());
        order.verify(ack).get(20, TimeUnit.SECONDS);
        order.verify(store).sent(claim);
        verify(store, never()).retry(any());
    }
    @Test void brokerFailureLeavesUnsentOutboxForBoundedRetry() {
        when(store.claim("OUTBOX")).thenReturn(List.of(claim));
        when(kafka.send(anyString(), anyString(), anyString())).thenReturn(CompletableFuture.failedFuture(new TimeoutException("broker down")));
        worker.publish();
        verify(store).retry(claim);
        verify(store, never()).sent(any());
    }
    @Test void malformedAndWrongKafkaKeyGoToQuarantineNotInbox() {
        worker.consume(new ConsumerRecord<>("checkout.payment.commands.v1", 0, 1, saga.toString(), "invalid"));
        worker.consume(new ConsumerRecord<>("checkout.payment.commands.v1", 0, 2, "wrong-key", claim.body()));
        verify(store).quarantine("MALFORMED", "invalid");
        verify(store).quarantine("INVALID_KAFKA_KEY", claim.body());
        verify(store, never()).accept(any());
    }
}

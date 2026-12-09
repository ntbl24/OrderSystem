package com.abug.payment.infrastructure.checkout;

import com.abug.payment.application.usecase.PaymentProviderRegistry;
import com.abug.payment.application.port.out.PaymentProvider;
import com.abug.payment.domain.model.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(name = "app.checkout.enabled", havingValue = "true")
public class PaymentCheckoutWorker {
    private final PaymentCheckoutStore store;
    private final PaymentProviderRegistry providers;
    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;
    private final String events;
    public PaymentCheckoutWorker(PaymentCheckoutStore store, PaymentProviderRegistry providers,
                                 KafkaTemplate<String, String> checkoutKafkaTemplate, JsonMapper json,
                                 @Value("${app.checkout.events-topic:checkout.payment.events.v1}") String events) {
        this.store = store; this.providers = providers; this.kafka = checkoutKafkaTemplate; this.json = json; this.events = events;
    }
    @KafkaListener(topics = "${app.checkout.commands-topic:checkout.payment.commands.v1}",
            groupId = "${app.checkout.group-id:payment-checkout-v1}", containerFactory = "checkoutKafkaListenerContainerFactory")
    public void consume(org.apache.kafka.clients.consumer.ConsumerRecord<String, String> record) {
        try {
            PaymentEnvelope e = json.readValue(record.value(), PaymentEnvelope.class);
            if (e.sagaId() == null || !e.sagaId().toString().equals(record.key())) {
                store.quarantine("INVALID_KAFKA_KEY", record.value()); return;
            }
        } catch (RuntimeException malformed) {
            store.quarantine("MALFORMED", record.value()); return;
        }
        store.accept(record.value());
    }

    @Scheduled(fixedDelayString = "${app.checkout.poll-ms:1000}")
    public void jobs() {
        for (var claim : store.claim("JOB")) {
            try {
                PaymentEnvelope e = json.readValue(claim.body(), PaymentEnvelope.class);
                Payment p = store.load(claim);
                PaymentAttempt a = p.getAttempts().getLast();
                PaymentProvider provider = providers.resolve(a.getProvider());
                // These calls are deliberately outside every local transaction.
                switch (e.type()) {
                    case "CreatePayment" -> {
                        if (!store.stopExpiredInitiation(claim)) store.initiated(claim, provider.initiate(new PaymentProvider.PaymentInitiationCommand(
                                a.getProviderReference(), p.getAmount(), p.getCurrencyCode(), e.text("clientIp"), a.getCreatedAt(), a.getExpiresAt())));
                    }
                    case "RecheckPayment" -> store.observed(claim, provider.retrieve(a.getProviderReference(), a.getCreatedAt()));
                    case "CancelPayment" -> store.observed(claim, provider.retrieve(a.getProviderReference(), a.getCreatedAt())); // VNPay local cancellation alone cannot prove nonpayment.
                    default -> throw new IllegalStateException("Invalid durable job");
                }
            } catch (RuntimeException uncertain) { store.retry(claim); }
        }
    }
    @Scheduled(fixedDelayString = "${app.checkout.poll-ms:1000}")
    public void publish() {
        for (var claim : store.claim("OUTBOX")) {
            try {
                PaymentEnvelope event = json.readValue(claim.body(), PaymentEnvelope.class);
                kafka.send(events, event.sagaId().toString(), claim.body()).get(20, TimeUnit.SECONDS);
                store.sent(claim);
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt(); store.retry(claim); return;
            } catch (Exception unavailable) { store.retry(claim); }
        }
    }
}

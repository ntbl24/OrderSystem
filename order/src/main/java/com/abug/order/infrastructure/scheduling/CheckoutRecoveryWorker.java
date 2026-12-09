package com.abug.order.infrastructure.scheduling;

import com.abug.order.application.port.out.CheckoutStore;
import com.abug.order.application.usecase.CheckoutOrchestrator;
import com.abug.order.infrastructure.persistence.CheckoutOutboxDelivery;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.checkout.enabled", havingValue = "true")
public class CheckoutRecoveryWorker {
    private static final Logger log = LoggerFactory.getLogger(CheckoutRecoveryWorker.class);

    private final CheckoutStore sagas;
    private final CheckoutOrchestrator orchestrator;
    private final CheckoutOutboxDelivery outbox;
    private final KafkaTemplate<String, String> kafka;
    private final Clock clock;

    @Scheduled(fixedDelayString = "${app.checkout.recovery-interval-ms:1000}")
    public void recover() {
        for (int i = 0; i < 20; i++) {
            var claim = sagas.claim(clock.instant());
            if (claim.isEmpty()) {
                break;
            }
            try {
                orchestrator.advance(claim.get());
            } catch (RuntimeException ex) {
                log.warn("Checkout recovery deferred: {}", claim.get().id());
            }
        }
    }

    @Scheduled(fixedDelayString = "${app.checkout.outbox-interval-ms:500}")
    public void publish() {
        for (int i = 0; i < 20; i++) {
            var claim = outbox.claim();
            if (claim.isEmpty()) {
                break;
            }
            var d = claim.get();
            boolean sent = false;
            try {
                kafka.send(d.topic(), d.key(), d.body()).get(15, TimeUnit.SECONDS);
                sent = true;
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } catch (Exception ex) {
                log.warn("Checkout outbox delivery deferred: {}", d.id());
            }
            outbox.finish(d, sent);
            if (Thread.currentThread().isInterrupted()) {
                return;
            }
        }
    }
}

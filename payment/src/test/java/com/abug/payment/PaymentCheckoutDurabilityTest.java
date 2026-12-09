package com.abug.payment;

import com.abug.payment.application.port.out.PaymentProvider;
import com.abug.payment.application.port.out.PaymentProvider.*;
import com.abug.payment.application.port.out.PaymentRepository;
import com.abug.payment.application.usecase.*;
import com.abug.payment.infrastructure.checkout.*;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:payment_durability;MODE=PostgreSQL;DB_CLOSE_DELAY=-1")
class PaymentCheckoutDurabilityTest {
    @Autowired PaymentCheckoutStore store;
    @Autowired PaymentRepository payments;
    @Autowired EntityManager em;
    @Autowired JsonMapper json;
    @Autowired PlatformTransactionManager transactions;
    @Autowired Clock clock;
    @Test void committedAttemptSurvivesRestartAndWebhookCaptureOutboxRollBackTogether() {
        TransactionTemplate tx = new TransactionTemplate(transactions);
        Instant now = clock.instant();
        UUID saga = UUID.randomUUID();
        var command = new PaymentEnvelope(UUID.randomUUID(), 1, "CreatePayment", "order", saga, UUID.randomUUID(),
                saga + ":payment", now, json.valueToTree(Map.of("userId", UUID.randomUUID(), "amount", 250000,
                        "provider", "vnpay", "currencyCode", "VND", "clientIp", "127.0.0.1", "expiresAt", now.plusSeconds(900))));
        store.accept(json.writeValueAsString(command)); // real committed inbox + business + durable intent
        var claim = store.claim("JOB").getFirst();
        var persisted = store.load(claim);
        var attempt = persisted.getAttempts().getFirst();
        assertThat(persisted.getCapturedAmount()).isZero();
        assertThat(attempt.getProviderReference()).hasSize(32);
        // Reload through a new helper instance and persistence context, simulating process-local state loss.
        tx.executeWithoutResult(status -> {
            em.clear();
            var restarted = new PaymentCheckoutStore(em, payments, json, clock);
            assertThat(restarted.load(claim).getAttempts().getFirst().getProviderReference()).isEqualTo(attempt.getProviderReference());
        });
        PaymentProvider provider = mock(PaymentProvider.class);
        when(provider.providerCode()).thenReturn("vnpay");
        when(provider.parseWebhook(any())).thenReturn(new NormalizedWebhookEvent(true, true,
                attempt.getProviderReference(), "987651234", 250000, "VND", true, "00"));
        var webhook = new PaymentWebhookService(new PaymentProviderRegistry(List.of(provider)), payments, clock);
        PaymentCheckoutStore failAfterOutbox = mock(PaymentCheckoutStore.class);
        doAnswer(call -> { store.captures(call.getArgument(0)); throw new IllegalStateException("injected crash before commit"); })
                .when(failAfterOutbox).captures(any());
        webhook.setCheckout(failAfterOutbox);
        assertThatThrownBy(() -> tx.execute(status -> webhook.handleWebhook("vnpay", new WebhookRequest(Map.of(), null, Map.of()))))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("injected crash");
        assertThat(store.load(claim).getCapturedAmount()).isZero();
        assertThat(tx.<Long>execute(status -> em.createQuery("select count(r) from CheckoutRecord r where r.kind='OUTBOX'", Long.class).getSingleResult())).isZero();
        webhook.setCheckout(store);
        assertThat(tx.execute(status -> webhook.handleWebhook("vnpay", new WebhookRequest(Map.of(), null, Map.of()))).rspCode()).isEqualTo("00");
        assertThat(store.load(claim).getCapturedAmount()).isEqualTo(250000);
        assertThat(tx.<Long>execute(status -> em.createQuery("select count(r) from CheckoutRecord r where r.kind='OUTBOX'", Long.class).getSingleResult())).isEqualTo(1);
    }
}

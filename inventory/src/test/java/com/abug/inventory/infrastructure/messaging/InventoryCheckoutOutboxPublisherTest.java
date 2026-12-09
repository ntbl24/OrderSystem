package com.abug.inventory.infrastructure.messaging;

import com.abug.inventory.application.port.out.ClockPort;
import com.abug.inventory.infrastructure.persistence.entity.InventoryOutboxEntity;
import com.abug.inventory.infrastructure.persistence.jpa.InventoryOutboxJpaRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:checkout-publisher;DB_CLOSE_DELAY=-1;MODE=PostgreSQL")
class InventoryCheckoutOutboxPublisherTest {
    @Autowired EntityManager em;
    @Autowired InventoryOutboxJpaRepository repository;
    @Autowired PlatformTransactionManager manager;
    private KafkaTemplate<String, String> kafka;
    private InventoryCheckoutOutboxPublisher publisher;
    private final Instant now = Instant.parse("2026-12-01T00:00:00Z");
    private UUID id;

    @BeforeEach @SuppressWarnings("unchecked") void setUp() {
        repository.deleteAll();
        kafka = mock(KafkaTemplate.class);
        ClockPort clock = () -> now;
        publisher = new InventoryCheckoutOutboxPublisher(em, clock, kafka, manager);
        var row = InventoryOutboxEntity.create(UUID.randomUUID(), "InventoryReleased", UUID.randomUUID(), "{}", now);
        row.routeTo("checkout.inventory.events.v1");
        id = repository.saveAndFlush(row).getId();
    }
    @Test void awaitsBrokerAcknowledgmentOutsideTransactionBeforeMarkingSent() {
        when(kafka.send(anyString(), anyString(), anyString())).thenAnswer(invocation -> {
            assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
            var claimed = repository.findById(id).orElseThrow();
            assertThat(claimed.getPublishedAt()).isNull();
            assertThat(claimed.getLeaseToken()).isNotNull();
            return CompletableFuture.completedFuture(null);
        });
        publisher.publish();
        assertThat(repository.findById(id).orElseThrow().getPublishedAt()).isEqualTo(now);
        verify(kafka).send(eq("checkout.inventory.events.v1"), anyString(), eq("{}"));
    }
    @Test void brokerFailureRetainsUnpublishedRowAndBacksOff() {
        when(kafka.send(anyString(), anyString(), anyString())).thenReturn(CompletableFuture.failedFuture(new RuntimeException("broker down")));
        publisher.publish();
        var row = repository.findById(id).orElseThrow();
        assertThat(row.getPublishedAt()).isNull();
        assertThat(row.getNextAttemptAt()).isAfter(now);
        assertThat(row.getAttempts()).isEqualTo(1);
        assertThat(row.getLeaseToken()).isNull();
    }
    @Test void stalePublisherCannotMarkReclaimedLease() {
        when(kafka.send(anyString(), anyString(), anyString())).thenAnswer(invocation -> {
            new TransactionTemplate(manager).executeWithoutResult(status ->
                    em.find(InventoryOutboxEntity.class, id).claim(now.plusSeconds(61)));
            return CompletableFuture.completedFuture(null);
        });
        publisher.publish();
        assertThat(repository.findById(id).orElseThrow().getPublishedAt()).isNull();
    }
    @Test void legacyLocalEventsRemainUnroutedAndUnpublished() {
        repository.deleteAll();
        var legacy = repository.saveAndFlush(InventoryOutboxEntity.create(UUID.randomUUID(), "LowStockAlert", UUID.randomUUID(), "{}", now));
        publisher.publish();
        verifyNoInteractions(kafka);
        assertThat(repository.findById(legacy.getId()).orElseThrow().getPublishedAt()).isNull();
    }
    @Test void exhaustionQuarantinesOutboxWithoutFalseSuccess() {
        var row = repository.findById(id).orElseThrow();
        for (int i = 0; i < 20; i++) { row.claim(now); row.retry(now); }
        assertThat(row.getQuarantined()).isTrue();
        assertThat(row.getPublishedAt()).isNull();
    }
}

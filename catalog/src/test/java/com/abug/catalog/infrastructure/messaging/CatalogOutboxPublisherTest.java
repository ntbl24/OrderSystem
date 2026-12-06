package com.abug.catalog.infrastructure.messaging;

import com.abug.catalog.infrastructure.persistence.integration.CatalogOutboxEntity;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogOutboxPublisherTest {
    @Mock
    private CatalogOutboxLeaseService leaseService;

    @Mock
    private KafkaTemplate<String, String> kafkaTemplate;

    @InjectMocks
    private CatalogOutboxPublisher publisher;

    @AfterEach
    void clearInterruptFlag() {
        Thread.interrupted();
    }

    @Test
    void publishPending_whenKafkaSendSucceeds_shouldMarkPublishedWithLeaseToken() {
        UUID eventId = UUID.randomUUID();
        UUID aggregateId = UUID.randomUUID();
        UUID leaseToken = UUID.randomUUID();
        CatalogOutboxEntity event = CatalogOutboxEntity.create(eventId, "ProductPublished", aggregateId, "{\"ok\":true}");
        event.claim(leaseToken, Instant.now().plusSeconds(300));

        when(leaseService.claimBatch(anyInt(), any(Duration.class))).thenReturn(List.of(event));
        CompletableFuture<SendResult<String, String>> future = CompletableFuture.completedFuture(null);
        when(kafkaTemplate.send("catalog-events", aggregateId.toString(), "{\"ok\":true}")).thenReturn(future);

        publisher.publishPending();

        verify(leaseService).markPublished(eventId, leaseToken);
        verifyNoMoreInteractions(leaseService);
    }

    @Test
    void publishPending_whenKafkaSendFails_shouldRecordFailureWithLeaseToken() {
        UUID eventId = UUID.randomUUID();
        UUID aggregateId = UUID.randomUUID();
        UUID leaseToken = UUID.randomUUID();
        CatalogOutboxEntity event = CatalogOutboxEntity.create(eventId, "ProductPublished", aggregateId, "{\"ok\":false}");
        event.claim(leaseToken, Instant.now().plusSeconds(300));

        when(leaseService.claimBatch(anyInt(), any(Duration.class))).thenReturn(List.of(event));
        CompletableFuture<SendResult<String, String>> failedFuture = new CompletableFuture<>();
        failedFuture.completeExceptionally(new RuntimeException("kafka unavailable"));
        when(kafkaTemplate.send("catalog-events", aggregateId.toString(), "{\"ok\":false}")).thenReturn(failedFuture);

        publisher.publishPending();

        verify(leaseService).recordFailure(eq(event), eq(leaseToken), any(), eq(10));
        verifyNoMoreInteractions(leaseService);
    }

    @Test
    void publishPending_whenInterrupted_shouldRestoreInterruptFlagAndStop() {
        UUID eventId = UUID.randomUUID();
        UUID aggregateId = UUID.randomUUID();
        UUID leaseToken = UUID.randomUUID();
        CatalogOutboxEntity event = CatalogOutboxEntity.create(eventId, "ProductPublished", aggregateId, "{}");
        event.claim(leaseToken, Instant.now().plusSeconds(300));

        when(leaseService.claimBatch(anyInt(), any(Duration.class))).thenReturn(List.of(event));
        CompletableFuture<SendResult<String, String>> incomplete = new CompletableFuture<>();
        when(kafkaTemplate.send("catalog-events", aggregateId.toString(), "{}")).thenReturn(incomplete);

        Thread.currentThread().interrupt();
        publisher.publishPending();

        assertThat(Thread.currentThread().isInterrupted()).isTrue();
        verify(leaseService).claimBatch(anyInt(), any(Duration.class));
        verifyNoMoreInteractions(leaseService);
    }
}

